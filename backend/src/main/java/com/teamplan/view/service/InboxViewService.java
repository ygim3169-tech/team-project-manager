package com.teamplan.view.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.entity.AssignRequest;
import com.teamplan.task.entity.Task;
import com.teamplan.task.repository.TaskRepository;
import com.teamplan.task.service.AssignRequestService;
import com.teamplan.task.service.TaskService;
import com.teamplan.team.entity.Team;
import com.teamplan.view.dto.InboxItem;
import com.teamplan.view.dto.InboxResponse;
import com.teamplan.view.dto.InboxTask;

import lombok.RequiredArgsConstructor;

/**
 * 요청함 조회 (features F7-2, api-spec F-3). 팀장 전용입니다.
 * 지금은 담당 요청만 담고, 팀 삭제·내보내기 요청은 팀 운영 단계(L9)에서 더합니다.
 */
@Service
@RequiredArgsConstructor
public class InboxViewService {

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final AssignRequestService assignRequestService;
    private final TaskRepository taskRepository;

    public InboxResponse getInbox(Long teamId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Team team = teamPermission.getTeam(teamId);
        if (!team.isLeader(loginUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name());
        }

        LocalDateTime now = kstClock.now();
        List<AssignRequest> requests = assignRequestService.findPendingRequestsInTeam(teamId, now);
        // 남은 시간이 적은 순
        requests.sort((a, b) -> a.getExpiresAt().compareTo(b.getExpiresAt()));

        List<InboxItem> items = new ArrayList<>();
        for (AssignRequest request : requests) {
            Task task = taskRepository.findById(request.getTaskId()).orElse(null);
            items.add(new InboxItem("ASSIGN_REQUEST", request.getId(), new InboxTask(task.getId(), task.getTitle()),
                    null, taskService.toUserRef(teamId, request.getRequesterId()),
                    kstClock.toOffset(request.getRequestedAt()), kstClock.toOffset(request.getExpiresAt()), null));
        }
        return new InboxResponse(items, kstClock.nowWithOffset());
    }
}
