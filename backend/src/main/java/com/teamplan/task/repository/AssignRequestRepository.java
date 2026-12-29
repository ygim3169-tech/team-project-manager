package com.teamplan.task.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.teamplan.task.entity.AssignRequest;

/**
 * 담당 요청 (erd C4 assign_request). save, findById는 JpaRepository의 것을 씁니다.
 */
public interface AssignRequestRepository extends JpaRepository<AssignRequest, Long> {

    /** 업무의 요청 전체, 요청 순 */
    List<AssignRequest> findByTaskIdOrderByIdAsc(Long taskId);
}
