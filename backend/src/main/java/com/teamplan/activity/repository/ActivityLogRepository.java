package com.teamplan.activity.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.teamplan.activity.entity.ActivityLog;

/**
 * 활동 기록 임시 저장소 (ArrayList). 추가와 조회만 있습니다.
 */
@Repository
public class ActivityLogRepository {

    private final List<ActivityLog> logs = new ArrayList<>();
    private long nextId = 1;

    /** 새 ID를 붙여 저장하고, 저장한 객체를 돌려줍니다. */
    public synchronized ActivityLog save(ActivityLog log) {
        log.assignId(nextId);
        nextId++;
        logs.add(log);
        return log;
    }

    /** 그 팀의 기록을 저장한 순서대로 돌려줍니다. 등록 결과를 확인할 때 씁니다. */
    public synchronized List<ActivityLog> findByTeamId(Long teamId) {
        List<ActivityLog> result = new ArrayList<>();
        for (ActivityLog log : logs) {
            if (log.getTeamId().equals(teamId)) {
                result.add(log);
            }
        }
        return result;
    }
}
