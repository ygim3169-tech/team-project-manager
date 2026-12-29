package com.teamplan.activity.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.teamplan.activity.entity.ActivityLog;

/**
 * 활동 기록 (erd E1 activity_log). 추가만 하고 고치거나 지우지 않습니다. save, findById는 JpaRepository의 것을 씁니다.
 */
public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    /** 팀의 기록 전체, 기록 순 */
    List<ActivityLog> findByTeamIdOrderByIdAsc(Long teamId);
}
