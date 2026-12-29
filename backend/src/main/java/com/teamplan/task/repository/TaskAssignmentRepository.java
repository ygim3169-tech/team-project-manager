package com.teamplan.task.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.teamplan.task.entity.TaskAssignment;

/**
 * 담당 배정 (erd C2 task_assignment). save, findById는 JpaRepository의 것을 씁니다.
 */
public interface TaskAssignmentRepository extends JpaRepository<TaskAssignment, Long> {

    /** 지금 담당 중인 배정(ended_at이 null), 배정 순 */
    List<TaskAssignment> findByTaskIdAndEndedAtIsNullOrderByIdAsc(Long taskId);
}
