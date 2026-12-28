package com.teamplan.common.service;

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
import com.teamplan.task.entity.AssignmentSource;
import com.teamplan.task.entity.Task;
import com.teamplan.task.entity.TaskAssignment;
import com.teamplan.task.entity.TaskStatus;
import com.teamplan.task.repository.TaskAssignmentRepository;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.team.entity.Team;
import com.teamplan.team.entity.TeamMember;
import com.teamplan.team.repository.TeamMemberRepository;
import com.teamplan.team.repository.TeamRepository;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;

/**
 * 로컬 개발용 가상 데이터 (DB 연동 전 단계에서만 씀, erd 4장과 프로토타입 홈 기준).
 * 서버가 시작될 때 한 번 저장소에 넣습니다. 서버를 다시 시작하면 처음 상태로 돌아갑니다.
 *
 * 회원: 1 김민지(팀 1 팀장) 2 이서준 3 박하은 4 최도윤 5 정유나 6 한지우(팀 1 탈퇴) 7 오세린(팀 2만)
 * 팀:   1 캡스톤 디자인 3조 / 2 다른 팀(오세린만) / 3 삭제된 팀(김민지·이서준 참여, 삭제됨)
 *
 * 마감일은 서버를 시작한 날(KST)을 프로토타입 기준일(2026-12-22)로 보고 계산합니다.
 * 그래서 언제 실행해도 프로토타입과 같은 D-n, 지연 표시가 나옵니다.
 */
@Service
@RequiredArgsConstructor
public class DevDataInitializer {

    private final KstClock kstClock;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final ActivityLogRepository activityLogRepository;

    private LocalDate today;
    private LocalDateTime now;
    private int createdOrder = 0;

    @PostConstruct
    public void loadDevData() {
        today = kstClock.today();
        now = kstClock.now();
        LocalDateTime longAgo = now.minusDays(30);

        // 회원 (저장 순서대로 ID 1~7)
        User minji = saveUser("minji@example.com", "김민지", longAgo);
        User seojun = saveUser("seojun@example.com", "이서준", longAgo);
        User haeun = saveUser("haeun@example.com", "박하은", longAgo);
        User doyun = saveUser("doyun@example.com", "최도윤", longAgo);
        User yuna = saveUser("yuna@example.com", "정유나", longAgo);
        User jiwoo = saveUser("jiwoo@example.com", "한지우", longAgo);
        User serin = saveUser("serin@example.com", "오세린", longAgo);

        // 팀 1: 캡스톤 디자인 3조 (팀장 김민지, ACTIVE 5명 + 탈퇴 1명)
        Team capstone = teamRepository.save(new Team("캡스톤 디자인 3조", 6, minji.getId(), minji.getId(), longAgo));
        Long teamId = capstone.getId();
        joinTeam(teamId, minji, longAgo);
        joinTeam(teamId, seojun, longAgo.plusHours(1));
        joinTeam(teamId, haeun, longAgo.plusHours(2));
        joinTeam(teamId, doyun, longAgo.plusHours(3));
        joinTeam(teamId, yuna, longAgo.plusHours(4));
        TeamMember jiwooMember = joinTeam(teamId, jiwoo, longAgo.plusHours(5));
        jiwooMember.leave(now.minusDays(3));

        // 팀 2: 다른 팀 (오세린만). 팀 1의 회원이 요청하면 404
        Team otherTeam = teamRepository.save(new Team("다른 팀", 6, serin.getId(), serin.getId(), longAgo));
        joinTeam(otherTeam.getId(), serin, longAgo);

        // 팀 3: 삭제된 팀 (김민지·이서준 참여). 요청하면 410
        Team deletedTeam = teamRepository.save(new Team("삭제된 팀", 6, minji.getId(), minji.getId(), longAgo));
        joinTeam(deletedTeam.getId(), minji, longAgo);
        joinTeam(deletedTeam.getId(), seojun, longAgo);
        deletedTeam.markDeleted(now.minusDays(1));

        // 팀 1 업무 — ② 이서준의 내 업무
        Task interview = saveTask(teamId, "인터뷰 질문지 작성", 0, minji);
        assign(interview, seojun, AssignmentSource.APPROVED, TaskStatus.IN_PROGRESS);
        Task research = saveTask(teamId, "자료 조사 보고서", 2, minji);
        assign(research, seojun, AssignmentSource.APPROVED, TaskStatus.IN_PROGRESS);
        assign(research, haeun, AssignmentSource.APPROVED, TaskStatus.TODO);
        Task survey = saveTask(teamId, "설문 문항 정리", 6, minji);
        assign(survey, seojun, AssignmentSource.AUTO, TaskStatus.TODO);
        Task outline = saveTask(teamId, "발표 자료 목차", 8, minji);
        assign(outline, seojun, AssignmentSource.APPROVED, TaskStatus.DONE);

        // ③ 담당자 없는 업무
        saveTask(teamId, "중간 발표 리허설 일정 잡기", 4, minji);
        saveTask(teamId, "참고 문헌 정리", 7, minji);
        saveTask(teamId, "시연 영상 촬영", 14, doyun);
        saveTask(teamId, "최종 보고서 표지 디자인", null, yuna);

        // ④ 다른 사람 업무
        Task minutes = saveTask(teamId, "회의록 정리", -1, minji);
        assign(minutes, yuna, AssignmentSource.APPROVED, TaskStatus.IN_PROGRESS);
        Task contact = saveTask(teamId, "인터뷰 대상 섭외", 1, minji);
        assign(contact, doyun, AssignmentSource.APPROVED, TaskStatus.IN_PROGRESS);
        Task compare = saveTask(teamId, "경쟁 서비스 비교표", 3, minji);
        assign(compare, haeun, AssignmentSource.APPROVED, TaskStatus.TODO);
        Task analysis = saveTask(teamId, "데이터 분석", 9, minji);
        assign(analysis, haeun, AssignmentSource.APPROVED, TaskStatus.TODO);
        assign(analysis, yuna, AssignmentSource.APPROVED, TaskStatus.TODO);
        Task prototype = saveTask(teamId, "프로토타입 제작", -2, minji);
        assign(prototype, minji, AssignmentSource.SELF, TaskStatus.DONE);
        // 탈퇴한 한지우가 완료한 업무: 완료한 배정은 그대로 남고 "(탈퇴한 팀원)"으로 보입니다(left=true).
        Task requirements = saveTask(teamId, "요구사항 정의서", -5, minji);
        assign(requirements, jiwoo, AssignmentSource.APPROVED, TaskStatus.DONE);

        // 팀 2의 업무 (팀 1 업무 ID가 1~14가 되도록 마지막에 저장)
        saveTask(otherTeam.getId(), "다른 팀의 업무", 3, serin);

        // 업무 상태는 담당자별 상태로 계산합니다(F8).
        List<Task> allTasks = new ArrayList<>(taskRepository.findByTeamIdAndDeletedAtIsNull(teamId));
        allTasks.addAll(taskRepository.findByTeamIdAndDeletedAtIsNull(otherTeam.getId()));
        for (Task task : allTasks) {
            recalculateStatus(task);
        }
    }

    private User saveUser(String email, String displayName, LocalDateTime createdAt) {
        return userRepository.save(new User(email, displayName, createdAt, createdAt));
    }

    private TeamMember joinTeam(Long teamId, User user, LocalDateTime joinedAt) {
        return teamMemberRepository.save(new TeamMember(teamId, user.getId(), joinedAt));
    }

    /**
     * 업무와 등록 기록(TASK_CREATED)을 저장합니다.
     * @param daysFromBase 프로토타입 기준일로부터 마감일까지의 날 수. 마감일이 없으면 null
     */
    private Task saveTask(Long teamId, String title, Integer daysFromBase, User createdBy) {
        LocalDate dueDate = null;
        if (daysFromBase != null) {
            dueDate = today.plusDays(daysFromBase);
        }
        createdOrder++;
        LocalDateTime createdAt = now.minusDays(10).plusMinutes(createdOrder);
        Task task = taskRepository.save(new Task(teamId, title, null, dueDate, createdBy.getId(), createdAt));
        activityLogRepository.save(new ActivityLog(teamId, ActivityCategory.TASK, ActivityEventType.TASK_CREATED,
                createdBy.getId(), task.getId(), task.getTitle(), createdAt));
        return task;
    }

    private void assign(Task task, User user, AssignmentSource source, TaskStatus status) {
        LocalDateTime assignedAt = task.getCreatedAt().plusHours(1);
        TaskAssignment assignment = new TaskAssignment(task.getId(), user.getId(), source, assignedAt);
        if (status != TaskStatus.TODO) {
            assignment.changeStatus(status, assignedAt.plusDays(1));
        }
        taskAssignmentRepository.save(assignment);
    }

    /** F8: 담당 0명 → 담당자 없음·TODO / 전원 TODO → TODO / 전원 DONE → DONE / 그 밖 → IN_PROGRESS */
    private void recalculateStatus(Task task) {
        List<TaskAssignment> assignments = taskAssignmentRepository.findActiveByTaskId(task.getId());
        if (assignments.isEmpty()) {
            task.applyAssignmentState(TaskStatus.TODO, true, task.getUpdatedAt());
            return;
        }
        boolean allTodo = true;
        boolean allDone = true;
        for (TaskAssignment assignment : assignments) {
            if (assignment.getStatus() != TaskStatus.TODO) {
                allTodo = false;
            }
            if (assignment.getStatus() != TaskStatus.DONE) {
                allDone = false;
            }
        }
        TaskStatus status = TaskStatus.IN_PROGRESS;
        if (allTodo) {
            status = TaskStatus.TODO;
        } else if (allDone) {
            status = TaskStatus.DONE;
        }
        task.applyAssignmentState(status, false, task.getUpdatedAt());
    }
}
