package com.teamplan.task.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.teamplan.task.entity.Task;

/**
 * 업무 (erd C1 task). save, findById는 JpaRepository의 것을 씁니다.
 */
public interface TaskRepository extends JpaRepository<Task, Long> {

    /** 삭제되지 않은 팀 업무, 등록 순 */
    List<Task> findByTeamIdAndDeletedAtIsNullOrderByIdAsc(Long teamId);
}
