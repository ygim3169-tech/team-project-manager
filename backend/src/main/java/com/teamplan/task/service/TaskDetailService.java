package com.teamplan.task.service;

import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.dto.FieldErrorDto;
import com.teamplan.common.dto.UserRef;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.dto.AssigneeCan;
import com.teamplan.task.dto.DetailAssignee;
import com.teamplan.task.dto.MyOfferRef;
import com.teamplan.task.dto.SentOfferRow;
import com.teamplan.task.dto.TaskDeleteResponse;
import com.teamplan.task.dto.TaskDetailCan;
import com.teamplan.task.dto.TaskDetailResponse;
import com.teamplan.task.dto.TaskRow;
import com.teamplan.task.dto.TaskUpdateRequest;
import com.teamplan.task.entity.AssignOffer;
import com.teamplan.task.entity.AssignRequest;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.team.entity.Team;
import com.teamplan.team.entity.TeamMember;
import com.teamplan.team.repository.TeamMemberRepository;
import com.teamplan.view.dto.MyRequest;

import lombok.RequiredArgsConstructor;

/**
 * 업무 상세·수정·삭제 (features F6-2·F6-3, api-spec E-2~E-4).
 * 수정과 삭제는 활동 기록에 남기지 않습니다(F6-2, F6-3).
 */
@Service
@RequiredArgsConstructor
public class TaskDetailService {

    private static final int TITLE_MAX = 100;
    private static final int DESCRIPTION_MAX = 2000;

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final TaskLookupService taskLookupService;
    private final AssignRequestService assignRequestService;
    private final AssignOfferService assignOfferService;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final TeamMemberRepository teamMemberRepository;

    /** E-2 업무 상세 → 200 */
    public TaskDetailResponse getDetail(Long teamId, Long taskId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Task task = taskLookupService.getTaskInTeam(teamId, taskId);
        taskLookupService.requireNotDeleted(task);
        return buildDetail(teamId, task, loginUserId);
    }

    /** E-3 업무 수정 → 200. 팀장, 등록자, 지금 담당자. 보낸 필드만 바꿉니다 */
    @Transactional
    public synchronized TaskDetailResponse update(Long teamId, Long taskId, Long loginUserId, TaskUpdateRequest body) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Task task = taskLookupService.getTaskInTeam(teamId, taskId);
        Team team = teamPermission.getTeam(teamId);
        boolean assignee = taskLookupService.findActiveAssignment(taskId, loginUserId) != null;
        if (!team.isLeader(loginUserId) && !task.getCreatedBy().equals(loginUserId) && !assignee) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }
        if (body == null) {
            throw new ValidationFailedException("version", "REQUIRED", "수정할 내용을 다시 불러와 주세요.");
        }

        // 입력 검증 (api-spec 0-6). 보내지 않은 필드는 지금 값을 그대로 씁니다.
        String title = task.getTitle();
        String description = task.getDescription();
        LocalDate dueDate = task.getDueDate();
        List<FieldErrorDto> errors = new ArrayList<>();
        if (body.isTitleSent()) {
            title = trimToNull(body.getTitle());
            if (title == null) {
                errors.add(new FieldErrorDto("title", "REQUIRED", "제목을 입력해 주세요."));
            } else if (countChars(title) > TITLE_MAX) {
                errors.add(new FieldErrorDto("title", "TOO_LONG", "제목은 100자까지 입력할 수 있습니다."));
            }
        }
        if (body.isDescriptionSent()) {
            description = trimToNull(body.getDescription());
            if (description != null && countChars(description) > DESCRIPTION_MAX) {
                errors.add(new FieldErrorDto("description", "TOO_LONG", "설명은 2,000자까지 입력할 수 있습니다."));
            }
        }
        if (body.isDueDateSent()) {
            dueDate = body.getDueDate();
            // 값을 바꿀 때만 오늘 이후인지 봅니다. 이미 지난 마감일을 그대로 두는 것은 됩니다.
            boolean changed = dueDate != null && !dueDate.equals(task.getDueDate());
            if (changed && dueDate.isBefore(kstClock.today())) {
                errors.add(new FieldErrorDto("dueDate", "PAST_DATE", "오늘 이후 날짜를 골라 주세요."));
            }
        }
        if (body.getVersion() == null) {
            errors.add(new FieldErrorDto("version", "REQUIRED", "수정할 내용을 다시 불러와 주세요."));
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        // 대상 상태 확인
        taskLookupService.requireNotDeleted(task);
        if (body.getVersion() != task.getVersion()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.VERSION_CONFLICT.name());
        }

        task.updateContent(title, description, dueDate, kstClock.now());
        return buildDetail(teamId, task, loginUserId);
    }

    /** E-4 업무 삭제 → 200. 팀장, 등록자. 대기 중인 담당 요청과 배정 제안을 함께 취소합니다 */
    @Transactional
    public synchronized TaskDeleteResponse delete(Long teamId, Long taskId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Task task = taskLookupService.getTaskInTeam(teamId, taskId);
        Team team = teamPermission.getTeam(teamId);
        if (!team.isLeader(loginUserId) && !task.getCreatedBy().equals(loginUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }
        taskLookupService.requireNotDeleted(task);

        LocalDateTime now = kstClock.now();
        int cancelled = assignRequestService.cancelPendingRequestsOfTask(taskId, now);
        cancelled = cancelled + assignOfferService.cancelPendingOffersOfTask(taskId, now);
        // 이 업무의 요청으로 생긴 투표를 닫는 처리는 투표 단계(L8)에서 붙입니다.
        task.markDeleted(now);
        return new TaskDeleteResponse(cancelled);
    }

    private TaskDetailResponse buildDetail(Long teamId, Task task, Long loginUserId) {
        Team team = teamPermission.getTeam(teamId);
        boolean leader = team.isLeader(loginUserId);
        LocalDateTime now = kstClock.now();
        TaskRow row = taskService.toTaskRow(task);

        // 담당자별 상태와 버튼
        List<DetailAssignee> assignees = new ArrayList<>();
        List<Long> assigneeIds = new ArrayList<>();
        TaskAssignment myAssignment = null;
        for (TaskAssignment assignment : taskAssignmentRepository.findByTaskIdAndEndedAtIsNullOrderByIdAsc(task.getId())) {
            assigneeIds.add(assignment.getUserId());
            if (assignment.getUserId().equals(loginUserId)) {
                myAssignment = assignment;
            }
            boolean mine = assignment.getUserId().equals(loginUserId);
            AssigneeCan can = new AssigneeCan(mine || leader, leader);
            assignees.add(new DetailAssignee(taskService.toUserRef(teamId, assignment.getUserId()),
                    assignment.getStatus(), assignment.isAutoAssigned(),
                    kstClock.toOffset(assignment.getAssignedAt()), can));
        }
        boolean assignee = myAssignment != null;

        // 배정 제안: 대기 중인 제안 목록과 제안할 수 있는 팀원은 팀장에게만 줍니다.
        List<AssignOffer> pendingOffers = assignOfferService.findPendingOffersOfTask(task.getId(), now);
        List<SentOfferRow> pendingOfferRows = null;
        List<UserRef> offerableUsers = null;
        if (leader) {
            pendingOfferRows = new ArrayList<>();
            List<Long> offeredIds = new ArrayList<>();
            for (AssignOffer offer : pendingOffers) {
                pendingOfferRows.add(assignOfferService.toSentOfferRow(teamId, offer));
                offeredIds.add(offer.getUserId());
            }
            offerableUsers = new ArrayList<>();
            for (TeamMember member : teamMemberRepository.findByTeamIdOrderByIdAsc(teamId)) {
                Long userId = member.getUserId();
                if (member.isActive() && !userId.equals(loginUserId)
                        && !assigneeIds.contains(userId) && !offeredIds.contains(userId)) {
                    offerableUsers.add(taskService.toUserRef(teamId, userId));
                }
            }
        }
        MyOfferRef myOffer = null;
        for (AssignOffer offer : pendingOffers) {
            if (offer.getUserId().equals(loginUserId)) {
                myOffer = new MyOfferRef(offer.getId(), kstClock.toOffset(offer.getExpiresAt()));
            }
        }

        // 내 담당 요청. 담당자가 되면 더 이상 보여 주지 않습니다(Q2).
        MyRequest myRequest = null;
        if (!assignee) {
            myRequest = assignRequestService.findMyRequest(task.getId(), loginUserId);
        }
        AssignRequest pendingRequest = assignRequestService.findPendingRequest(task.getId(), loginUserId, now);
        int linkedPendingCount = assignRequestService.countPendingRequestsOfTask(task.getId(), now) + pendingOffers.size();

        boolean creator = task.getCreatedBy().equals(loginUserId);
        TaskDetailCan can = new TaskDetailCan(
                leader || creator || assignee,
                leader || creator,
                !leader && !assignee && pendingRequest == null,
                pendingRequest != null,
                leader && !assignee,
                leader,
                assignee && myAssignment.isAutoAssigned());

        return new TaskDetailResponse(row.getTaskId(), row.getTitle(), row.getStatus(), row.isUnassigned(),
                row.getDue(), row.getCreatedBy(), task.getDescription(), kstClock.toOffset(task.getCreatedAt()),
                task.getVersion(), assignees, pendingOfferRows, myOffer, myRequest, linkedPendingCount,
                offerableUsers, can, kstClock.nowWithOffset());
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

    private int countChars(String value) {
        return value.codePointCount(0, value.length());
    }
}
