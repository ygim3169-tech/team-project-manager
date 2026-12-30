package com.teamplan.task.service;

import jakarta.transaction.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.common.dto.ConflictWithUsersException;
import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.dto.FieldErrorDto;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.DuplicateKey;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.dto.OfferAcceptResponse;
import com.teamplan.task.dto.OfferCreateRequest;
import com.teamplan.task.dto.OfferCreateResponse;
import com.teamplan.task.dto.SentOfferRow;
import com.teamplan.task.entity.AssignOffer;
import com.teamplan.task.entity.AssignOfferStatus;
import com.teamplan.task.entity.AssignmentSource;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.repository.AssignOfferRepository;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.team.entity.Team;

import lombok.RequiredArgsConstructor;

/**
 * 팀장의 배정 제안 (features F6-5, api-spec E-6~E-8).
 * 24시간 미응답 퇴출은 예약 작업 단계(L9)에서 붙입니다. 지금은 기한이 지나면 수락·거절만 막습니다(409 EXPIRED).
 * 업무 등록과 함께 보내는 제안(E-1 offerUserIds)은 TaskService.createTask를 고쳐야 해서 L5 허락 뒤에 붙입니다.
 */
@Service
@RequiredArgsConstructor
public class AssignOfferService {

    /** 대기 중인 제안은 업무·받는 사람마다 1개 (02_create_tables.sql) */
    private static final String UK_OFFER_PENDING = "uk_assign_offer_pending";

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final TaskLookupService taskLookupService;
    private final TaskStatusCalculator taskStatusCalculator;
    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final AssignOfferRepository assignOfferRepository;

    /** E-6 배정 제안 보내기 → 201. 팀장만. 전부 성공하거나 전부 실패합니다 */
    @Transactional
    public OfferCreateResponse sendOffers(Long teamId, Long taskId, Long loginUserId, OfferCreateRequest body) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Team team = teamPermission.getTeam(teamId);
        Task task = taskLookupService.getTaskInTeam(teamId, taskId);
        if (!team.isLeader(loginUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }

        // 입력 검증: 1명 이상, 본인이 아닌 ACTIVE 팀원. 중복은 하나로 합칩니다.
        List<Long> userIds = new ArrayList<>();
        if (body != null && body.getUserIds() != null) {
            for (Long userId : body.getUserIds()) {
                if (userId != null && !userIds.contains(userId)) {
                    userIds.add(userId);
                }
            }
        }
        if (userIds.isEmpty()) {
            throw new ValidationFailedException("userIds", "REQUIRED", "제안을 보낼 팀원을 골라 주세요.");
        }
        List<FieldErrorDto> errors = new ArrayList<>();
        for (int i = 0; i < userIds.size(); i++) {
            Long userId = userIds.get(i);
            String field = "userIds[" + i + "]";
            if (userId.equals(loginUserId)) {
                errors.add(new FieldErrorDto(field, "NOT_ALLOWED_TARGET", "본인에게는 제안을 보낼 수 없습니다."));
            } else if (!teamPermission.isActiveMember(teamId, userId)) {
                errors.add(new FieldErrorDto(field, "NOT_A_TEAM_MEMBER", "이 팀의 팀원이 아닙니다."));
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        // 대상 상태 확인
        taskLookupService.requireNotDeleted(task);
        LocalDateTime now = kstClock.now();
        List<Long> alreadyAssignees = new ArrayList<>();
        List<Long> alreadyOffered = new ArrayList<>();
        for (Long userId : userIds) {
            if (taskLookupService.findActiveAssignment(taskId, userId) != null) {
                alreadyAssignees.add(userId);
            } else if (findPendingOfferOfTask(taskId, userId) != null) {
                alreadyOffered.add(userId);
            }
        }
        if (!alreadyAssignees.isEmpty()) {
            throw new ConflictWithUsersException(ErrorCode.ALREADY_ASSIGNEE, alreadyAssignees);
        }
        if (!alreadyOffered.isEmpty()) {
            throw new ConflictWithUsersException(ErrorCode.DUPLICATE_PENDING, alreadyOffered);
        }

        List<SentOfferRow> sent = new ArrayList<>();
        for (Long userId : userIds) {
            AssignOffer offer;
            try {
                offer = assignOfferRepository.save(new AssignOffer(taskId, userId, loginUserId, now));
            } catch (DataIntegrityViolationException ex) {
                // 같은 제안이 거의 동시에 두 번 들어와 위 검사를 둘 다 통과한 경우. 전체를 취소합니다
                if (DuplicateKey.isViolated(ex, UK_OFFER_PENDING)) {
                    List<Long> duplicated = new ArrayList<>();
                    duplicated.add(userId);
                    throw new ConflictWithUsersException(ErrorCode.DUPLICATE_PENDING, duplicated);
                }
                throw ex;
            }
            sent.add(toSentOfferRow(teamId, offer));
        }
        return new OfferCreateResponse(sent);
    }

    /** E-7 배정 제안 수락 → 200. 받은 본인만 */
    @Transactional
    public OfferAcceptResponse accept(Long teamId, Long offerId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        AssignOffer offer = getOfferInTeam(teamId, offerId);
        Task task = taskRepository.findById(offer.getTaskId()).orElse(null);
        LocalDateTime now = kstClock.now();
        checkRespondable(offer, task, loginUserId, now);
        if (taskLookupService.findActiveAssignment(task.getId(), loginUserId) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.ALREADY_ASSIGNEE.name());
        }

        offer.accept(now);
        TaskAssignment assignment;
        try {
            assignment = taskAssignmentRepository.save(
                    new TaskAssignment(task.getId(), loginUserId, AssignmentSource.OFFER, now));
        } catch (DataIntegrityViolationException ex) {
            // [수락]이 거의 동시에 두 번 들어오면 늦은 쪽은 409 ALREADY_HANDLED (api-spec 0-10)
            if (DuplicateKey.isViolated(ex, TaskLookupService.UK_ASSIGNMENT_ACTIVE)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.ALREADY_HANDLED.name());
            }
            throw ex;
        }
        taskStatusCalculator.recalculate(task, now);
        return new OfferAcceptResponse(task.getId(), assignment.getStatus());
    }

    /** E-8 배정 제안 거절 → 204. 받은 본인만. 업무는 그대로입니다 */
    @Transactional
    public void reject(Long teamId, Long offerId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        AssignOffer offer = getOfferInTeam(teamId, offerId);
        Task task = taskRepository.findById(offer.getTaskId()).orElse(null);
        LocalDateTime now = kstClock.now();
        checkRespondable(offer, task, loginUserId, now);
        offer.reject(now);
    }

    // ----- 화면 조회와 업무 삭제가 함께 쓰는 처리 -----

    /** 그 사람이 이 팀에서 받은, 대기 중(24시간 안)인 제안. 응답 기한이 가까운 순 */
    public List<AssignOffer> findPendingOffersFor(Long teamId, Long userId, LocalDateTime now) {
        List<AssignOffer> result = new ArrayList<>();
        for (AssignOffer offer : assignOfferRepository.findByUserIdOrderByIdAsc(userId)) {
            Task task = taskRepository.findById(offer.getTaskId()).orElse(null);
            if (task != null && task.getTeamId().equals(teamId) && !task.isDeleted() && offer.isPendingAt(now)) {
                result.add(offer);
            }
        }
        result.sort((a, b) -> a.getExpiresAt().compareTo(b.getExpiresAt()));
        return result;
    }

    /**
     * 그 업무의 대기 중(PENDING)인 제안 전체.
     * 24시간이 지나도 퇴출 예약 작업(L9) 전까지는 PENDING으로 남으므로 기한은 보지 않습니다(사용자 결정 2026-12-29).
     * 받은 사람이 응답할 수 있는지는 isPendingAt으로 따로 봅니다.
     */
    public List<AssignOffer> findPendingOffersOfTask(Long taskId) {
        List<AssignOffer> result = new ArrayList<>();
        for (AssignOffer offer : assignOfferRepository.findByTaskIdOrderByIdAsc(taskId)) {
            if (offer.isPending()) {
                result.add(offer);
            }
        }
        return result;
    }

    /** 그 업무에서 그 사람에게 간 대기 중(PENDING)인 제안. 없으면 null */
    public AssignOffer findPendingOfferOfTask(Long taskId, Long userId) {
        for (AssignOffer offer : findPendingOffersOfTask(taskId)) {
            if (offer.getUserId().equals(userId)) {
                return offer;
            }
        }
        return null;
    }

    /** 업무를 삭제할 때 대기 중(PENDING)인 제안을 모두 취소하고 그 수를 돌려줍니다(E-4). 24시간이 지난 제안도 취소합니다 */
    public int cancelPendingOffersOfTask(Long taskId) {
        int count = 0;
        for (AssignOffer offer : findPendingOffersOfTask(taskId)) {
            offer.cancel();
            count++;
        }
        return count;
    }

    public SentOfferRow toSentOfferRow(Long teamId, AssignOffer offer) {
        return new SentOfferRow(offer.getId(), taskService.toUserRef(teamId, offer.getUserId()),
                kstClock.toOffset(offer.getExpiresAt()));
    }

    private AssignOffer getOfferInTeam(Long teamId, Long offerId) {
        AssignOffer offer = assignOfferRepository.findById(offerId).orElse(null);
        if (offer == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name());
        }
        Task task = taskRepository.findById(offer.getTaskId()).orElse(null);
        if (task == null || !task.getTeamId().equals(teamId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND.name());
        }
        return offer;
    }

    /** 수락·거절 전 확인 (api-spec E-7 실패 표) */
    private void checkRespondable(AssignOffer offer, Task task, Long loginUserId, LocalDateTime now) {
        if (!offer.getUserId().equals(loginUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }
        if (offer.getStatus() != AssignOfferStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.ALREADY_HANDLED.name());
        }
        if (!now.isBefore(offer.getExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.EXPIRED.name());
        }
        if (task.isDeleted()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ErrorCode.TASK_DELETED.name());
        }
    }
}
