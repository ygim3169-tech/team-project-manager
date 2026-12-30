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
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.activity.entity.ActivityCategory;
import com.teamplan.activity.entity.ActivityEventType;
import com.teamplan.activity.entity.ActivityLog;
import com.teamplan.activity.repository.ActivityLogRepository;
import com.teamplan.auth.entity.User;
import com.teamplan.auth.repository.UserRepository;
import com.teamplan.common.dto.Due;
import com.teamplan.common.dto.DueLevel;
import com.teamplan.common.dto.FieldErrorDto;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.dto.TaskCreateRequest;
import com.teamplan.task.dto.TaskCreateResponse;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskStatus;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.team.repository.TeamMemberRepository;

/**
 * TaskService.createTask 단위 테스트 (features F6-1, api-spec E-1·0-3·0-6).
 * 실제 createTask를 부르고, Repository·TeamPermission·KstClock만 Mockito로 대신합니다.
 * Spring 컨텍스트와 MySQL은 쓰지 않습니다.
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final Long TEAM_ID = 1L;
    private static final Long LOGIN_USER_ID = 2L;
    private static final Long SAVED_TASK_ID = 16L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 18, 0, 0);

    @Mock
    private TeamPermission teamPermission;
    @Mock
    private KstClock kstClock;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TeamMemberRepository teamMemberRepository;
    @Mock
    private TaskRepository taskRepository;
    @Mock
    private TaskAssignmentRepository taskAssignmentRepository;
    @Mock
    private ActivityLogRepository activityLogRepository;

    @InjectMocks
    private TaskService taskService;

    // ----- 정상 -----

    @Test
    void 정상_앞뒤_공백을_지우고_담당자_없는_할_일로_저장하고_활동_기록을_남긴다() {
        when(kstClock.today()).thenReturn(TODAY);
        givenSaveAndResponse();

        TaskCreateResponse response = taskService.createTask(TEAM_ID, LOGIN_USER_ID,
                request("  보고서 표지 만들기  ", "   ", TODAY));

        // 저장한 업무: 공백 정리, 공백만 있는 설명은 null, 할 일 + 담당자 없는 업무
        ArgumentCaptor<Task> savedTask = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(savedTask.capture());
        Task task = savedTask.getValue();
        assertThat(task.getTeamId()).isEqualTo(TEAM_ID);
        assertThat(task.getTitle()).isEqualTo("보고서 표지 만들기");
        assertThat(task.getDescription()).isNull();
        assertThat(task.getDueDate()).isEqualTo(TODAY);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.isUnassigned()).isTrue();
        assertThat(task.getCreatedBy()).isEqualTo(LOGIN_USER_ID);
        assertThat(task.getCreatedAt()).isEqualTo(NOW);

        // 활동 기록: TASK_CREATED, 등록한 사람, 저장된 업무 ID, 그 순간의 제목
        ArgumentCaptor<ActivityLog> savedLog = ArgumentCaptor.forClass(ActivityLog.class);
        verify(activityLogRepository).save(savedLog.capture());
        ActivityLog log = savedLog.getValue();
        assertThat(log.getTeamId()).isEqualTo(TEAM_ID);
        assertThat(log.getCategory()).isEqualTo(ActivityCategory.TASK);
        assertThat(log.getEventType()).isEqualTo(ActivityEventType.TASK_CREATED);
        assertThat(log.getActorUserId()).isEqualTo(LOGIN_USER_ID);
        assertThat(log.getTaskId()).isEqualTo(SAVED_TASK_ID);
        assertThat(log.getTaskTitle()).isEqualTo("보고서 표지 만들기");
        assertThat(log.getCreatedAt()).isEqualTo(NOW);

        // 응답 (201 본문): TaskRow + offers=[]
        assertThat(response.getTask().getTaskId()).isEqualTo(SAVED_TASK_ID);
        assertThat(response.getTask().getTitle()).isEqualTo("보고서 표지 만들기");
        assertThat(response.getTask().getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(response.getTask().isUnassigned()).isTrue();
        assertThat(response.getTask().getAssignees()).isEmpty();
        assertThat(response.getTask().getCreatedBy().getUserId()).isEqualTo(LOGIN_USER_ID);
        assertThat(response.getTask().getCreatedBy().getDisplayName()).isEqualTo("이서준");
        assertThat(response.getTask().getCreatedBy().isLeft()).isFalse();
        assertThat(response.getOffers()).isEmpty();
        verify(teamPermission).requireActiveMember(TEAM_ID, LOGIN_USER_ID);
    }

    @Test
    void 정상_마감일이_없으면_오늘_날짜를_보지_않고_그대로_등록한다() {
        givenSaveAndResponse();

        taskService.createTask(TEAM_ID, LOGIN_USER_ID, request("회의록 정리", "  지난주 회의  ", null));

        ArgumentCaptor<Task> savedTask = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(savedTask.capture());
        assertThat(savedTask.getValue().getDueDate()).isNull();
        assertThat(savedTask.getValue().getDescription()).isEqualTo("지난주 회의");
        verify(kstClock, never()).today();
    }

    @Test
    void 정상_경계값_이모지_제목_100자와_설명_2000자는_등록된다() {
        givenSaveAndResponse();
        String title = "😀".repeat(100);           // 이모지 1개 = 1자 (String.length()로는 200)
        String description = "가".repeat(2000);

        taskService.createTask(TEAM_ID, LOGIN_USER_ID, request(title, description, null));

        ArgumentCaptor<Task> savedTask = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(savedTask.capture());
        assertThat(savedTask.getValue().getTitle()).isEqualTo(title);
        assertThat(savedTask.getValue().getDescription()).hasSize(2000);
    }

    // ----- 실패: 입력 오류 400. 아무것도 저장하지 않습니다 -----

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void 실패_제목이_없거나_공백뿐이면_400_REQUIRED이고_저장하지_않는다(String title) {
        ValidationFailedException ex = assertThrows(ValidationFailedException.class,
                () -> taskService.createTask(TEAM_ID, LOGIN_USER_ID, request(title, null, null)));

        assertBadRequest(ex);
        assertFieldErrors(ex.getFieldErrors(), "title:REQUIRED");
        assertNothingSaved();
    }

    @Test
    void 실패_제목이_101자면_400_TOO_LONG이고_저장하지_않는다() {
        ValidationFailedException ex = assertThrows(ValidationFailedException.class,
                () -> taskService.createTask(TEAM_ID, LOGIN_USER_ID, request("가".repeat(101), null, null)));

        assertBadRequest(ex);
        assertFieldErrors(ex.getFieldErrors(), "title:TOO_LONG");
        assertNothingSaved();
    }

    @Test
    void 실패_설명이_2001자면_400_TOO_LONG이고_저장하지_않는다() {
        ValidationFailedException ex = assertThrows(ValidationFailedException.class,
                () -> taskService.createTask(TEAM_ID, LOGIN_USER_ID, request("설명 길이 확인", "가".repeat(2001), null)));

        assertBadRequest(ex);
        assertFieldErrors(ex.getFieldErrors(), "description:TOO_LONG");
        assertNothingSaved();
    }

    @Test
    void 실패_어제_마감일이면_400_PAST_DATE이고_저장하지_않는다() {
        when(kstClock.today()).thenReturn(TODAY);

        ValidationFailedException ex = assertThrows(ValidationFailedException.class,
                () -> taskService.createTask(TEAM_ID, LOGIN_USER_ID, request("마감일 확인", null, TODAY.minusDays(1))));

        assertBadRequest(ex);
        assertFieldErrors(ex.getFieldErrors(), "dueDate:PAST_DATE");
        assertNothingSaved();
    }

    @Test
    void 실패_여러_입력이_틀리면_입력란별_오류를_한_번에_모두_돌려준다() {
        when(kstClock.today()).thenReturn(TODAY);

        ValidationFailedException ex = assertThrows(ValidationFailedException.class,
                () -> taskService.createTask(TEAM_ID, LOGIN_USER_ID, request("  ", "가".repeat(2001), TODAY.minusDays(1))));

        assertBadRequest(ex);
        assertFieldErrors(ex.getFieldErrors(), "title:REQUIRED", "description:TOO_LONG", "dueDate:PAST_DATE");
        assertNothingSaved();
    }

    // ----- 실패: 팀원 검사 (api-spec 0-3: 404·410이 입력 검사 400보다 먼저) -----

    @ParameterizedTest
    @CsvSource({"NOT_FOUND, NOT_FOUND", "GONE, NOT_A_MEMBER"})
    void 실패_팀원_검사에_걸리면_그_오류를_그대로_내고_입력은_보지_않으며_저장하지_않는다(HttpStatus status, String code) {
        doThrow(new ResponseStatusException(status, code)).when(teamPermission).requireActiveMember(TEAM_ID, LOGIN_USER_ID);

        // 제목도 비어 있지만 400이 아니라 팀원 검사 오류가 나와야 합니다.
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> taskService.createTask(TEAM_ID, LOGIN_USER_ID, request("   ", null, TODAY.minusDays(1))));

        assertThat(ex).isNotInstanceOf(ValidationFailedException.class);
        assertThat(ex.getStatusCode()).isEqualTo(status);
        assertThat(ex.getReason()).isEqualTo(code);
        verifyNoInteractions(kstClock);
        assertNothingSaved();
    }

    // ----- 도우미 -----

    private TaskCreateRequest request(String title, String description, LocalDate dueDate) {
        TaskCreateRequest request = new TaskCreateRequest();
        request.setTitle(title);
        request.setDescription(description);
        request.setDueDate(dueDate);
        return request;
    }

    /** 저장이 성공하는 경우: DB가 ID를 붙여 주는 것처럼 하고, 응답 변환에 필요한 값을 줍니다. */
    private void givenSaveAndResponse() {
        when(kstClock.now()).thenReturn(NOW);
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task task = invocation.getArgument(0);
            ReflectionTestUtils.setField(task, "id", SAVED_TASK_ID);
            return task;
        });
        when(kstClock.toDue(any(), any())).thenReturn(new Due(null, null, DueLevel.NONE));
        User user = new User("seojun@example.com", "hash", "이서준", NOW);
        ReflectionTestUtils.setField(user, "id", LOGIN_USER_ID);
        when(userRepository.findById(LOGIN_USER_ID)).thenReturn(Optional.of(user));
        when(teamPermission.isActiveMember(TEAM_ID, LOGIN_USER_ID)).thenReturn(true);
    }

    private void assertBadRequest(ValidationFailedException ex) {
        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getReason()).isEqualTo("VALIDATION_FAILED");
    }

    /** expected: "field:code" 형식, 순서까지 같아야 합니다. */
    private void assertFieldErrors(List<FieldErrorDto> errors, String... expected) {
        assertThat(errors).hasSize(expected.length);
        for (int i = 0; i < expected.length; i++) {
            assertThat(errors.get(i).getField() + ":" + errors.get(i).getCode()).isEqualTo(expected[i]);
        }
    }

    /** 검증에 실패하면 업무도 활동 기록도 저장하지 않습니다(CLAUDE.md "검증이 끝나기 전에 저장하지 않음"). */
    private void assertNothingSaved() {
        verify(taskRepository, never()).save(any());
        verify(activityLogRepository, never()).save(any());
    }
}
