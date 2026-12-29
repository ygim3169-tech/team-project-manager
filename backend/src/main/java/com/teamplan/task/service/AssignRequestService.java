package com.teamplan.task.service;

import jakarta.transaction.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.dto.UserRef;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.dto.ApproveResponse;
import com.teamplan.task.dto.AssigneeRef;
import com.teamplan.task.dto.MyRequestResponse;
import com.teamplan.task.dto.RejectRequest;
import com.teamplan.task.dto.SelfAssignResponse;
import com.teamplan.task.entity.AssignRequest;
import com.teamplan.task.entity.AssignRequestStatus;
import com.teamplan.task.entity.AssignmentSource;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.repository.AssignRequestRepository;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.team.entity.Team;
import com.teamplan.view.dto.MyRequest;

import lombok.RequiredArgsConstructor;

/**
 * 담당 요청과 승인·거절, 팀장의 자기 지정 (features F7-1~F7-4, api-spec F-1·F-2·F-4~F-6).
 * 담당 요청·승인·거절·취소와 자기 지정은 활동 기록에 남기지 않습니다(F7-3, Q13).
 * 바꾸는 메서드는 synchronized로 같은 요청이 두 번 처리되지 않게 합니다(api-spec 0-10, DB 연동 전).
 */
@Service
@RequiredArgsConstructor
public class AssignRequestService {

    private static final int REJECT_REASON_MAX = 200;

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final TaskLookupService taskLookupService;
    private final TaskStatusCalculator taskStatusCalculator;
    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final AssignRequestRepository assignRequestRepository;

    /** F-1 담당 요청 → 201. 팀장 외 팀원만 */
    @Transactional
    public synchronized MyRequestResponse requestAssign(Long teamId, Long taskId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Team team = teamPermission.getTeam(teamId);
        Task task = taskLookupService.getTaskInTeam(teamId, taskId);
        if (team.isLeader(loginUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }
        taskLookupService.requireNotDeleted(task);

        LocalDateTime now = kstClock.now();
        if (taskLookupService.findActiveAssignment(taskId, loginUserId) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.ALREADY_ASSIGNEE.name());
        }
        if (findPendingRequest(taskId, loginUserId, now) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_PENDING.name());
        }

        AssignRequest request = assignRequestRepository.save(new AssignRequest(taskId, loginUserId, now));
        return new MyRequestResponse(toMyRequest(request));
    }

    /** F-2 담당 요청 취소 → 204. 요청한 본인만, 처리되기 전까지 */
    @Transactional
    public synchronized void cancelRequest(Long teamId, Long requestId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        AssignRequest request = getRequestInTeam(teamId, requestId);
        if (!request.getRequesterId().equals(loginUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }
        if (!request.isPendingAt(kstClock.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.ALREADY_HANDLED.name());
        }
        request.cancel();
    }

    /** F-4 담당 요청 승인 → 200. 팀장만 */
    @Transactional
    public synchronized ApproveResponse approve(Long teamId, Long requestId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        requireLeader(teamId, loginUserId);
        AssignRequest request = getRequestInTeam(teamId, requestId);
        Task task = taskRepository.findById(request.getTaskId()).orElse(null);

        LocalDateTime now = kstClock.now();
        checkHandleable(teamId, request, task, now);
        if (taskLookupService.findActiveAssignment(task.getId(), request.getRequesterId()) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.ALREADY_ASSIGNEE.name());
        }

        request.approve(loginUserId, now);
        TaskAssignment assignment = taskAssignmentRepository.save(
                new TaskAssignment(task.getId(), request.getRequesterId(), AssignmentSource.APPROVED, now));
        taskStatusCalculator.recalculate(task, now);

        UserRef user = taskService.toUserRef(teamId, assignment.getUserId());
        AssigneeRef assignee = new AssigneeRef(user, assignment.getStatus(), assignment.isAutoAssigned());
        return new ApproveResponse(task.getId(), assignee);
    }

    /** F-5 담당 요청 거절 → 204. 팀장만. 사유는 선택 입력, 200자까지(Q2) */
    @Transactional
    public synchronized void reject(Long teamId, Long requestId, Long loginUserId, RejectRequest body) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        requireLeader(teamId, loginUserId);
        AssignRequest request = getRequestInTeam(teamId, requestId);

        String reason = null;
        if (body != null) {
            reason = trimToNull(body.getRejectReason());
        }
        if (reason != null && reason.codePointCount(0, reason.length()) > REJECT_REASON_MAX) {
            throw new ValidationFailedException("rejectReason", "TOO_LONG", "거절 사유는 200자까지 입력할 수 있습니다.");
        }

        Task task = taskRepository.findById(request.getTaskId()).orElse(null);
        LocalDateTime now = kstClock.now();
        checkHandleable(teamId, request, task, now);
        request.reject(loginUserId, reason, now);
    }

    /** F-6 팀장의 자기 지정 → 200. 승인 없이 바로 담당자(할 일)가 됩니다(F7-4) */
    @Transactional
    public synchronized SelfAssignResponse selfAssign(Long teamId, Long taskId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        requireLeader(teamId, loginUserId);
        Task task = taskLookupService.getTaskInTeam(teamId, taskId);
        taskLookupService.requireNotDeleted(task);
        if (taskLookupService.findActiveAssignment(taskId, loginUserId) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.ALREADY_ASSIGNEE.name());
        }

        LocalDateTime now = kstClock.now();
        TaskAssignment assignment = taskAssignmentRepository.save(
                new TaskAssignment(taskId, loginUserId, AssignmentSource.SELF, now));
        taskStatusCalculator.recalculate(task, now);
        return new SelfAssignResponse(taskId, assignment.getStatus(), task.isUnassigned());
    }

    // ----- 화면 조회(홈, 업무 상세, 요청함, 배너)가 함께 쓰는 처리 -----

    /** 그 사람의 대기 중(12시간 안)인 요청. 없으면 null */
    public AssignRequest findPendingRequest(Long taskId, Long userId, LocalDateTime now) {
        for (AssignRequest request : assignRequestRepository.findByTaskIdOrderByIdAsc(taskId)) {
            if (request.getRequesterId().equals(userId) && request.isPendingAt(now)) {
                return request;
            }
        }
        return null;
    }

    /**
     * 화면에 보여 줄 내 요청 상태 (api-spec D-2 MyRequest).
     * 가장 최근 요청이 대기 중·거절됨·투표로 넘어감이면 보여 주고, 취소·승인이면 null입니다(Q2).
     */
    public MyRequest findMyRequest(Long taskId, Long userId) {
        AssignRequest latest = null;
        for (AssignRequest request : assignRequestRepository.findByTaskIdOrderByIdAsc(taskId)) {
            if (request.getRequesterId().equals(userId)) {
                latest = request;
            }
        }
        if (latest == null) {
            return null;
        }
        if (latest.getStatus() == AssignRequestStatus.CANCELLED || latest.getStatus() == AssignRequestStatus.APPROVED) {
            return null;
        }
        return toMyRequest(latest);
    }

    /** 그 팀에서 대기 중(12시간 안)인 담당 요청 전체. 삭제된 업무는 뺍니다 */
    public List<AssignRequest> findPendingRequestsInTeam(Long teamId, LocalDateTime now) {
        List<AssignRequest> result = new ArrayList<>();
        for (Task task : taskRepository.findByTeamIdAndDeletedAtIsNullOrderByIdAsc(teamId)) {
            for (AssignRequest request : assignRequestRepository.findByTaskIdOrderByIdAsc(task.getId())) {
                if (request.isPendingAt(now)) {
                    result.add(request);
                }
            }
        }
        return result;
    }

    /** 업무를 삭제할 때 대기 중인 요청을 모두 취소하고 그 수를 돌려줍니다(E-4) */
    public int cancelPendingRequestsOfTask(Long taskId, LocalDateTime now) {
        int count = 0;
        for (AssignRequest request : assignRequestRepository.findByTaskIdOrderByIdAsc(taskId)) {
            if (request.isPendingAt(now)) {
                request.cancel();
                count++;
            }
        }
        return count;
    }

    /** 대기 중인 요청 수(업무 삭제 미리 보기) */
    public int countPendingRequestsOfTask(Long taskId, LocalDateTime now) {
        int count = 0;
        for (AssignRequest request : assignRequestRepository.findByTaskIdOrderByIdAsc(taskId)) {
            if (request.isPendingAt(now)) {
                count++;
            }
        }
        return count;
    }

    private MyRequest toMyRequest(AssignRequest request) {
        if (request.getStatus() == AssignRequestStatus.PENDING) {
            return new MyRequest(request.getId(), request.getStatus().name(), null,
                    kstClock.toOffset(request.getExpiresAt()), null);
        }
        // 투표로 넘어간 경우의 voteId는 투표 단계(L8)에서 채웁니다.
        return new MyRequest(request.getId(), request.getStatus().name(), request.getRejectReason(), null, null);
    }

    private void requireLeader(Long teamId, Long loginUserId) {
        Team team = teamPermission.getTeam(teamId);
        if (!team.isLeader(loginUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }
    }

    /** 요청과 그 업무가 이 팀의 것인지 확인합니다. 아니면 404 */
    private AssignRequest getRequestInTeam(Long teamId, Long requestId) {
        AssignRequest request = assignRequestRepository.findById(requestId).orElse(null);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name());
        }
        Task task = taskRepository.findById(request.getTaskId()).orElse(null);
        if (task == null || !task.getTeamId().equals(teamId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name());
        }
        return request;
    }

    /** 승인·거절 전 상태 확인 (api-spec F-4 실패 표) */
    private void checkHandleable(Long teamId, AssignRequest request, Task task, LocalDateTime now) {
        if (!request.isPendingAt(now)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.ALREADY_HANDLED.name());
        }
        if (task.isDeleted()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.TASK_DELETED.name());
        }
        if (!teamPermission.isActiveMember(teamId, request.getRequesterId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.REQUESTER_LEFT.name());
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed;
    }
}
