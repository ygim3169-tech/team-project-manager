package com.teamplan.task.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.activity.entity.ActivityCategory;
import com.teamplan.activity.entity.ActivityEventType;
import com.teamplan.activity.entity.ActivityLog;
import com.teamplan.activity.repository.ActivityLogRepository;
import com.teamplan.common.dto.UserRef;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.dto.StatusChangeRequest;
import com.teamplan.task.dto.StatusChangeResponse;
import com.teamplan.task.entity.AssignmentSource;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.entity.TaskStatus;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.team.entity.Team;

/**
 * AssigneeService.changeStatus 단위 테스트 (features F8·0-1, api-spec F-7).
 * 실제 changeStatus를 부릅니다. Repository·TeamPermission·KstClock·TaskService(응답의 사람 변환)는 Mockito로 대신합니다.
 * 업무 찾기(TaskLookupService)와 업무 전체 상태 계산(TaskStatusCalculator)은 실제 객체에 가짜 Repository를 넣어 씁니다.
 * 404·409 판단과 상태 재계산(F8의 핵심 규칙)이 그 두 클래스에 있어서, 그것까지 실제 코드로 확인하기 위해서입니다.
 * Spring 컨텍스트와 MySQL은 쓰지 않습니다.
 *
 * 가상 데이터: 팀 1(팀장 김민지 1), 업무 2 "자료 조사 보고서"(팀 1), 담당자 이서준 2·박하은 3
 */
@ExtendWith(MockitoExtension.class)
class AssigneeServiceTest {

    private static final Long TEAM_ID = 1L;
    private static final Long TASK_ID = 2L;
    private static final Long LEADER_ID = 1L;
    private static final Long SEOJUN_ID = 2L;
    private static final Long HAEUN_ID = 3L;
    private static final Long DOYUN_ID = 4L;   // 팀원이지만 업무 2의 담당자가 아님
    private static final LocalDateTime ASSIGNED_AT = LocalDateTime.of(2026, 12, 20, 9, 0, 0);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 18, 0, 0);

    @Mock
    private TeamPermission teamPermission;
    @Mock
    private KstClock kstClock;
    @Mock
    private TaskService taskService;
    @Mock
    private TaskRepository taskRepository;
    @Mock
    private TaskAssignmentRepository taskAssignmentRepository;
    @Mock
    private ActivityLogRepository activityLogRepository;

    private AssigneeService assigneeService;

    private Team team;
    private Task task;
    private TaskAssignment seojun;
    private TaskAssignment haeun;
    /** 요청 직전 업무의 수정 시각. 실패한 요청 뒤에도 이 값 그대로여야 합니다. */
    private LocalDateTime taskUpdatedAtBefore;

    @BeforeEach
    void setUp() {
        TaskLookupService taskLookupService = new TaskLookupService(taskRepository, taskAssignmentRepository);
        TaskStatusCalculator taskStatusCalculator = new TaskStatusCalculator(taskAssignmentRepository);
        assigneeService = new AssigneeService(teamPermission, kstClock, taskService, taskLookupService,
                taskStatusCalculator, activityLogRepository);

        team = new Team("팀플랜 1팀", 6, LEADER_ID, LEADER_ID, ASSIGNED_AT);
        task = new Task(TEAM_ID, "자료 조사 보고서", null, LocalDate.of(2026, 12, 24), LEADER_ID, ASSIGNED_AT);
        ReflectionTestUtils.setField(task, "id", TASK_ID);
        seojun = new TaskAssignment(TASK_ID, SEOJUN_ID, AssignmentSource.APPROVED, ASSIGNED_AT);
        haeun = new TaskAssignment(TASK_ID, HAEUN_ID, AssignmentSource.APPROVED, ASSIGNED_AT);
        // 시작 상태: 두 사람 모두 할 일 → 업무도 할 일, 담당자 있음
        task.applyAssignmentState(TaskStatus.TODO, false, ASSIGNED_AT);
        taskUpdatedAtBefore = task.getUpdatedAt();
    }

    // ----- 정상 -----

    @Test
    void 정상_본인이_진행_중으로_바꾸면_업무가_진행_중이_되고_기록을_남긴다() {
        givenTeamAndTask();
        givenAssignments();
        givenNowAndUserRef(SEOJUN_ID, "이서준");

        StatusChangeResponse response = assigneeService.changeStatus(TEAM_ID, TASK_ID, SEOJUN_ID, SEOJUN_ID,
                body(TaskStatus.IN_PROGRESS));

        // 응답: 바뀐 담당자와 다시 계산한 업무 상태
        assertThat(response.getAssignee().getUser().getUserId()).isEqualTo(SEOJUN_ID);
        assertThat(response.getAssignee().getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(response.getTaskStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        // 저장될 상태: 내 배정만 바뀌고, 다른 담당자는 그대로
        assertThat(seojun.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(seojun.getStatusChangedAt()).isEqualTo(NOW);
        assertThat(haeun.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(task.isUnassigned()).isFalse();

        ActivityLog log = capturedLog();
        assertThat(log.getTeamId()).isEqualTo(TEAM_ID);
        assertThat(log.getCategory()).isEqualTo(ActivityCategory.TASK);
        assertThat(log.getEventType()).isEqualTo(ActivityEventType.STATUS_CHANGED);
        assertThat(log.getActorUserId()).isEqualTo(SEOJUN_ID);
        assertThat(log.getOnBehalfOfUserId()).isNull();
        assertThat(log.getTaskId()).isEqualTo(TASK_ID);
        assertThat(log.getTaskTitle()).isEqualTo("자료 조사 보고서");
        assertThat(log.getDetail()).containsEntry("from", "TODO").containsEntry("to", "IN_PROGRESS").hasSize(2);
        assertThat(log.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void 정상_마지막_담당자까지_완료하면_업무도_완료가_된다() {
        seojun.changeStatus(TaskStatus.IN_PROGRESS, ASSIGNED_AT);
        haeun.changeStatus(TaskStatus.DONE, ASSIGNED_AT);
        task.applyAssignmentState(TaskStatus.IN_PROGRESS, false, ASSIGNED_AT);
        givenTeamAndTask();
        givenAssignments();
        givenNowAndUserRef(SEOJUN_ID, "이서준");

        StatusChangeResponse response = assigneeService.changeStatus(TEAM_ID, TASK_ID, SEOJUN_ID, SEOJUN_ID,
                body(TaskStatus.DONE));

        assertThat(response.getTaskStatus()).isEqualTo(TaskStatus.DONE);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.DONE);
        assertThat(capturedLog().getDetail()).containsEntry("from", "IN_PROGRESS").containsEntry("to", "DONE");
    }

    @Test
    void 정상_완료를_할_일로_되돌리면_업무가_진행_중으로_돌아가고_되돌린_기록이_남는다() {
        seojun.changeStatus(TaskStatus.DONE, ASSIGNED_AT);
        haeun.changeStatus(TaskStatus.DONE, ASSIGNED_AT);
        task.applyAssignmentState(TaskStatus.DONE, false, ASSIGNED_AT);
        givenTeamAndTask();
        givenAssignments();
        givenNowAndUserRef(SEOJUN_ID, "이서준");

        StatusChangeResponse response = assigneeService.changeStatus(TEAM_ID, TASK_ID, SEOJUN_ID, SEOJUN_ID,
                body(TaskStatus.TODO));

        // 한 명은 완료, 한 명은 할 일 → 업무는 진행 중 (F8)
        assertThat(response.getAssignee().getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(response.getTaskStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(capturedLog().getDetail()).containsEntry("from", "DONE").containsEntry("to", "TODO");
    }

    @Test
    void 정상_팀장이_대신_바꾸면_기록에_바꾼_팀장과_원래_담당자가_함께_남는다() {
        givenTeamAndTask();
        givenAssignments();
        givenNowAndUserRef(SEOJUN_ID, "이서준");

        StatusChangeResponse response = assigneeService.changeStatus(TEAM_ID, TASK_ID, SEOJUN_ID, LEADER_ID,
                body(TaskStatus.DONE));

        assertThat(response.getAssignee().getUser().getUserId()).isEqualTo(SEOJUN_ID);
        assertThat(seojun.getStatus()).isEqualTo(TaskStatus.DONE);
        ActivityLog log = capturedLog();
        assertThat(log.getActorUserId()).isEqualTo(LEADER_ID);
        assertThat(log.getOnBehalfOfUserId()).isEqualTo(SEOJUN_ID);
    }

    @Test
    void 정상_지금과_같은_값이면_아무것도_바꾸지_않고_기록도_남기지_않는다() {
        givenTeamAndTask();
        givenAssignments();
        when(taskService.toUserRef(TEAM_ID, SEOJUN_ID)).thenReturn(new UserRef(SEOJUN_ID, "이서준", false));

        StatusChangeResponse response = assigneeService.changeStatus(TEAM_ID, TASK_ID, SEOJUN_ID, SEOJUN_ID,
                body(TaskStatus.TODO));

        assertThat(response.getAssignee().getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(response.getTaskStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(seojun.getStatusChangedAt()).isNull();
        assertThat(task.getUpdatedAt()).isEqualTo(ASSIGNED_AT);
        verify(activityLogRepository, never()).save(any());
        verify(kstClock, never()).now();
    }

    // ----- 실패: 상태와 기록은 그대로입니다 -----

    @Test
    void 실패_팀원이_남의_담당_건을_바꾸면_403_FORBIDDEN() {
        givenTeamAndTask();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> assigneeService.changeStatus(TEAM_ID, TASK_ID, HAEUN_ID, SEOJUN_ID, body(TaskStatus.DONE)));

        assertError(ex, HttpStatus.FORBIDDEN, "FORBIDDEN");
        assertNothingChanged();
    }

    @Test
    void 실패_상태_값이_없으면_400_VALIDATION_FAILED() {
        givenTeamAndTask();

        ValidationFailedException ex = assertThrows(ValidationFailedException.class,
                () -> assigneeService.changeStatus(TEAM_ID, TASK_ID, SEOJUN_ID, SEOJUN_ID, body(null)));

        assertError(ex, HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
        assertThat(ex.getFieldErrors()).hasSize(1);
        assertThat(ex.getFieldErrors().get(0).getField()).isEqualTo("status");
        assertThat(ex.getFieldErrors().get(0).getCode()).isEqualTo("REQUIRED");
        assertNothingChanged();
    }

    @Test
    void 실패_삭제된_업무면_409_TASK_DELETED() {
        task.markDeleted(ASSIGNED_AT.plusDays(1));
        taskUpdatedAtBefore = task.getUpdatedAt();
        givenTeamAndTask();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> assigneeService.changeStatus(TEAM_ID, TASK_ID, SEOJUN_ID, SEOJUN_ID, body(TaskStatus.DONE)));

        assertError(ex, HttpStatus.CONFLICT, "TASK_DELETED");
        assertNothingChanged();
    }

    @Test
    void 실패_그_업무의_담당자가_아니면_404_NOT_FOUND() {
        givenTeamAndTask();
        givenAssignments();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> assigneeService.changeStatus(TEAM_ID, TASK_ID, DOYUN_ID, DOYUN_ID, body(TaskStatus.DONE)));

        assertError(ex, HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertNothingChanged();
    }

    @Test
    void 실패_다른_팀의_업무면_404_NOT_FOUND() {
        Task otherTeamTask = new Task(2L, "다른 팀 업무", null, null, 7L, ASSIGNED_AT);
        ReflectionTestUtils.setField(otherTeamTask, "id", TASK_ID);
        when(teamPermission.getTeam(TEAM_ID)).thenReturn(team);
        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(otherTeamTask));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> assigneeService.changeStatus(TEAM_ID, TASK_ID, SEOJUN_ID, SEOJUN_ID, body(TaskStatus.DONE)));

        assertError(ex, HttpStatus.NOT_FOUND, "NOT_FOUND");
        verify(activityLogRepository, never()).save(any());
    }

    @Test
    void 실패_팀원_검사에_걸리면_410을_그대로_내고_업무를_찾지도_않는다() {
        doThrow(new ResponseStatusException(HttpStatus.GONE, "NOT_A_MEMBER"))
                .when(teamPermission).requireActiveMember(TEAM_ID, SEOJUN_ID);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> assigneeService.changeStatus(TEAM_ID, TASK_ID, SEOJUN_ID, SEOJUN_ID, body(TaskStatus.DONE)));

        assertError(ex, HttpStatus.GONE, "NOT_A_MEMBER");
        verify(teamPermission, never()).getTeam(any());
        verifyNoInteractions(taskRepository, taskAssignmentRepository, activityLogRepository);
        assertNothingChanged();
    }

    // ----- 도우미 -----

    private StatusChangeRequest body(TaskStatus status) {
        StatusChangeRequest request = new StatusChangeRequest();
        request.setStatus(status);
        return request;
    }

    private void givenTeamAndTask() {
        when(teamPermission.getTeam(TEAM_ID)).thenReturn(team);
        when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
    }

    /** 업무 2의 진행 중인 배정: 이서준, 박하은 (같은 객체라 상태가 바뀌면 재계산에도 반영됩니다) */
    private void givenAssignments() {
        List<TaskAssignment> assignments = new ArrayList<>();
        assignments.add(seojun);
        assignments.add(haeun);
        when(taskAssignmentRepository.findByTaskIdAndEndedAtIsNullOrderByIdAsc(TASK_ID)).thenReturn(assignments);
    }

    private void givenNowAndUserRef(Long userId, String displayName) {
        when(kstClock.now()).thenReturn(NOW);
        when(taskService.toUserRef(TEAM_ID, userId)).thenReturn(new UserRef(userId, displayName, false));
    }

    private ActivityLog capturedLog() {
        ArgumentCaptor<ActivityLog> captor = ArgumentCaptor.forClass(ActivityLog.class);
        verify(activityLogRepository).save(captor.capture());
        return captor.getValue();
    }

    private void assertError(ResponseStatusException ex, HttpStatus status, String code) {
        assertThat(ex.getStatusCode()).isEqualTo(status);
        assertThat(ex.getReason()).isEqualTo(code);
    }

    /** 실패하면 담당자별 상태·업무 상태가 처음 그대로이고 활동 기록도 없습니다. */
    private void assertNothingChanged() {
        assertThat(seojun.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(seojun.getStatusChangedAt()).isNull();
        assertThat(haeun.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.getUpdatedAt()).isEqualTo(taskUpdatedAtBefore);
        verify(activityLogRepository, never()).save(any());
    }
}
