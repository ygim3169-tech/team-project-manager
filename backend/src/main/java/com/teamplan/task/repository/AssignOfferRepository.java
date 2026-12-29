package com.teamplan.task.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.teamplan.task.entity.AssignOffer;

/**
 * 배정 제안 (erd C3 assign_offer). save, findById는 JpaRepository의 것을 씁니다.
 */
public interface AssignOfferRepository extends JpaRepository<AssignOffer, Long> {

    /** 업무의 제안 전체, 만든 순 */
    List<AssignOffer> findByTaskIdOrderByIdAsc(Long taskId);

    /** 받은 사람의 제안 전체, 만든 순 */
    List<AssignOffer> findByUserIdOrderByIdAsc(Long userId);
}
