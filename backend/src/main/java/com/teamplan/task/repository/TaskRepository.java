package com.teamplan.task.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.teamplan.task.entity.Task;

/**
 * 업무 임시 저장소 (ArrayList). 등록과 목록 조회가 같은 저장소를 씁니다.
 */
@Repository
public class TaskRepository {

    private final List<Task> tasks = new ArrayList<>();
    private long nextId = 1;

    /** 새 ID를 붙여 저장하고, 저장한 객체를 돌려줍니다. */
    public synchronized Task save(Task task) {
        task.assignId(nextId);
        nextId++;
        tasks.add(task);
        return task;
    }

    /** ID로 찾습니다. 없으면 null입니다. */
    public synchronized Task findById(Long id) {
        for (Task task : tasks) {
            if (task.getId().equals(id)) {
                return task;
            }
        }
        return null;
    }

    /** 그 팀의 삭제되지 않은 업무를 저장한 순서대로 돌려줍니다. */
    public synchronized List<Task> findByTeamIdAndDeletedAtIsNull(Long teamId) {
        List<Task> result = new ArrayList<>();
        for (Task task : tasks) {
            if (task.getTeamId().equals(teamId) && !task.isDeleted()) {
                result.add(task);
            }
        }
        return result;
    }
}
