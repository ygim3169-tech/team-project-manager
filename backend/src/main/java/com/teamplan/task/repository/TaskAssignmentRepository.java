package com.teamplan.task.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.teamplan.task.entity.TaskAssignment;

/**
 * 담당 배정 임시 저장소 (ArrayList)
 */
@Repository
public class TaskAssignmentRepository {

    private final List<TaskAssignment> assignments = new ArrayList<>();
    private long nextId = 1;

    /** 새 ID를 붙여 저장하고, 저장한 객체를 돌려줍니다. */
    public synchronized TaskAssignment save(TaskAssignment assignment) {
        assignment.assignId(nextId);
        nextId++;
        assignments.add(assignment);
        return assignment;
    }

    /**
     * 그 업무를 지금 담당 중인 배정(endedAt이 null)을 담당한 순서대로 돌려줍니다.
     * 저장한 순서가 담당한 순서와 같아서 따로 정렬하지 않습니다.
     */
    public synchronized List<TaskAssignment> findActiveByTaskId(Long taskId) {
        List<TaskAssignment> result = new ArrayList<>();
        for (TaskAssignment assignment : assignments) {
            if (assignment.getTaskId().equals(taskId) && assignment.isActive()) {
                result.add(assignment);
            }
        }
        return result;
    }
}
