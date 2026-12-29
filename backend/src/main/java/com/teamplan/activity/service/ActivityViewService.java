package com.teamplan.activity.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.teamplan.activity.dto.ActivityItem;
import com.teamplan.activity.dto.ActivityResponse;
import com.teamplan.activity.dto.ActivityTaskRef;
import com.teamplan.activity.entity.ActivityCategory;
import com.teamplan.activity.entity.ActivityLog;
import com.teamplan.activity.repository.ActivityLogRepository;
import com.teamplan.common.dto.UserRef;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.entity.Task;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.task.service.TaskService;

import lombok.RequiredArgsConstructor;

/**
 * 활동 기록 조회 (features F12·F18, api-spec D-5).
 * 최신순(created_at DESC, id DESC)으로 size개씩 나눠 줍니다. cursor는 직전 응답의 마지막 logId입니다.
 */
@Service
@RequiredArgsConstructor
public class ActivityViewService {

    private static final int DEFAULT_SIZE = 50;
    private static final int MAX_SIZE = 100;

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final TaskRepository taskRepository;
    private final ActivityLogRepository activityLogRepository;

    public ActivityResponse getActivity(Long teamId, Long loginUserId, Long cursor, Integer size, ActivityCategory category) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        int pageSize = DEFAULT_SIZE;
        if (size != null) {
            if (size < 1 || size > MAX_SIZE) {
                throw new ValidationFailedException("size", "OUT_OF_RANGE", "1~100 사이로 입력해 주세요.");
            }
            pageSize = size;
        }

        // 구분으로 거른 뒤 최신순으로 정렬
        List<ActivityLog> logs = new ArrayList<>();
        for (ActivityLog log : activityLogRepository.findByTeamIdOrderByIdAsc(teamId)) {
            if (category == null || log.getCategory() == category) {
                logs.add(log);
            }
        }
        logs.sort((a, b) -> {
            int byTime = b.getCreatedAt().compareTo(a.getCreatedAt());
            if (byTime != 0) {
                return byTime;
            }
            return b.getId().compareTo(a.getId());
        });

        // cursor 다음 항목부터 시작합니다. 없는 cursor면 처음부터 줍니다.
        int start = 0;
        if (cursor != null) {
            for (int i = 0; i < logs.size(); i++) {
                if (logs.get(i).getId().equals(cursor)) {
                    start = i + 1;
                }
            }
        }
        int end = Math.min(start + pageSize, logs.size());

        List<ActivityItem> items = new ArrayList<>();
        for (int i = start; i < end; i++) {
            items.add(toItem(teamId, logs.get(i)));
        }
        Long nextCursor = null;
        if (end < logs.size() && !items.isEmpty()) {
            nextCursor = items.get(items.size() - 1).getLogId();
        }
        return new ActivityResponse(items, nextCursor, kstClock.nowWithOffset());
    }

    private ActivityItem toItem(Long teamId, ActivityLog log) {
        UserRef actor = null;
        if (log.getActorUserId() != null) {
            actor = taskService.toUserRef(teamId, log.getActorUserId());
        }
        UserRef onBehalfOf = null;
        if (log.getOnBehalfOfUserId() != null) {
            onBehalfOf = taskService.toUserRef(teamId, log.getOnBehalfOfUserId());
        }
        ActivityTaskRef taskRef = null;
        if (log.getTaskId() != null) {
            Task task = taskRepository.findById(log.getTaskId()).orElse(null);
            boolean deleted = task == null || task.isDeleted();
            taskRef = new ActivityTaskRef(log.getTaskId(), log.getTaskTitle(), deleted);
        }
        return new ActivityItem(log.getId(), kstClock.toOffset(log.getCreatedAt()), log.getCategory(),
                log.getEventType(), actor, onBehalfOf, taskRef, null, null, log.getDetail());
    }
}
