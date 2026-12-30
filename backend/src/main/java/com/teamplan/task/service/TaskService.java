package com.teamplan.task.service;

import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.teamplan.activity.entity.ActivityCategory;
import com.teamplan.activity.entity.ActivityEventType;
import com.teamplan.activity.entity.ActivityLog;
import com.teamplan.activity.repository.ActivityLogRepository;
import com.teamplan.auth.entity.User;
import com.teamplan.auth.repository.UserRepository;
import com.teamplan.common.dto.Due;
import com.teamplan.common.dto.FieldErrorDto;
import com.teamplan.common.dto.UserRef;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.common.service.TextInput;
import com.teamplan.task.dto.AssigneeRef;
import com.teamplan.task.dto.TaskCreateRequest;
import com.teamplan.task.dto.TaskCreateResponse;
import com.teamplan.task.dto.TaskRow;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.team.repository.TeamMemberRepository;

import lombok.RequiredArgsConstructor;

/**
 * 업무 처리.
 * - createTask: 업무 등록 (사용자 결정 2026-12-24로 AI가 작성)
 * - checkTitle, checkDescription, checkDueDate: 업무 입력 검증. 등록(E-1)과 수정(E-3)이 함께 씁니다(코드 리뷰 R6, 사용자 결정 2026-12-29).
 * - toTaskRow, toUserRef: 응답 변환. 등록 응답과 홈 목록 조회가 함께 씁니다.
 */
@Service
@RequiredArgsConstructor
public class TaskService {

    private static final int TITLE_MAX = 100;
    private static final int DESCRIPTION_MAX = 2000;

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final UserRepository userRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final ActivityLogRepository activityLogRepository;

    /**
     * 업무 등록 (api-spec E-1, features F6-1)
     *
     * @param teamId      주소의 팀 ID
     * @param loginUserId 지금 사용자 ID (Controller가 검증된 JWT의 sub를 넘김)
     * @param request     제목·설명·마감일
     * @return 201 응답 본문 { task: TaskRow, offers: [] }
     */
    @Transactional
    public TaskCreateResponse createTask(Long teamId, Long loginUserId, TaskCreateRequest request) {
        // 1. 팀원 확인 (api-spec 0-3: 401 → 404 → 410). 업무 등록 권한은 팀원 전체입니다.
        teamPermission.requireActiveMember(teamId, loginUserId);

        // 2. 입력 정리와 검증 (api-spec 0-6). 앞뒤 공백을 지우고, 공백만 있으면 입력하지 않은 것으로 봅니다.
        List<FieldErrorDto> errors = new ArrayList<>();
        String title = checkTitle(request.getTitle(), errors);
        String description = checkDescription(request.getDescription(), errors);
        LocalDate dueDate = request.getDueDate();
        checkDueDate(dueDate, errors);
        if (!errors.isEmpty()) {
            throw new ValidationFailedException(errors);
        }

        // 3. 검증을 모두 통과한 뒤에만 저장합니다. 생성자가 status=TODO, unassigned=true를 넣습니다.
        LocalDateTime now = kstClock.now();
        Task task = taskRepository.save(new Task(teamId, title, description, dueDate, loginUserId, now));

        // 4. 활동 기록 (features F6-1). 업무 제목은 기록하는 순간의 사본입니다.
        activityLogRepository.save(new ActivityLog(teamId, ActivityCategory.TASK, ActivityEventType.TASK_CREATED,
                loginUserId, task.getId(), task.getTitle(), now));

        // 5. 응답. 배정 제안 단계 전이라 offers는 빈 목록입니다.
        return new TaskCreateResponse(toTaskRow(task), new ArrayList<>());
    }

    /** 업무 제목: 1~100자. 정리한 값을 돌려주고, 문제가 있으면 errors에 더합니다(api-spec 0-6). */
    public String checkTitle(String value, List<FieldErrorDto> errors) {
        String title = TextInput.trimToNull(value);
        if (title == null) {
            errors.add(new FieldErrorDto("title", "REQUIRED", "제목을 입력해 주세요."));
        } else if (TextInput.countChars(title) > TITLE_MAX) {
            errors.add(new FieldErrorDto("title", "TOO_LONG", "제목은 100자까지 입력할 수 있습니다."));
        }
        return title;
    }

    /** 업무 설명: 2,000자까지, 비우면 null. 정리한 값을 돌려주고, 문제가 있으면 errors에 더합니다. */
    public String checkDescription(String value, List<FieldErrorDto> errors) {
        String description = TextInput.trimToNull(value);
        if (description != null && TextInput.countChars(description) > DESCRIPTION_MAX) {
            errors.add(new FieldErrorDto("description", "TOO_LONG", "설명은 2,000자까지 입력할 수 있습니다."));
        }
        return description;
    }

    /** 새로 정하는 마감일: 오늘(KST) 또는 그 이후. 없으면(null) 통과합니다. */
    public void checkDueDate(LocalDate dueDate, List<FieldErrorDto> errors) {
        if (dueDate != null && dueDate.isBefore(kstClock.today())) {
            errors.add(new FieldErrorDto("dueDate", "PAST_DATE", "오늘 이후 날짜를 골라 주세요."));
        }
    }

    /** 업무를 목록 한 줄(TaskRow)로 바꿉니다. 지금 담당 중인 사람만 담당한 순서대로 넣습니다. */
    public TaskRow toTaskRow(Task task) {
        List<AssigneeRef> assignees = new ArrayList<>();
        List<TaskAssignment> assignments = taskAssignmentRepository.findByTaskIdAndEndedAtIsNullOrderByIdAsc(task.getId());
        for (TaskAssignment assignment : assignments) {
            UserRef user = toUserRef(task.getTeamId(), assignment.getUserId());
            assignees.add(new AssigneeRef(user, assignment.getStatus(), assignment.isAutoAssigned()));
        }

        Due due = kstClock.toDue(task.getDueDate(), task.getStatus());
        UserRef createdBy = toUserRef(task.getTeamId(), task.getCreatedBy());
        return new TaskRow(task.getId(), task.getTitle(), task.getStatus(), task.isUnassigned(),
                due, assignees, createdBy);
    }

    /** 사람 한 명을 UserRef로 바꿉니다. 지금 그 팀의 ACTIVE 팀원이 아니면 left=true입니다. */
    public UserRef toUserRef(Long teamId, Long userId) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            throw new IllegalStateException("저장소에 없는 회원입니다: " + userId);
        }
        boolean left = !teamPermission.isActiveMember(teamId, userId);
        return new UserRef(user.getId(), user.getDisplayName(), left);
    }
}
