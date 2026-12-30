package com.teamplan.task.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.teamplan.task.dto.AssignmentStateResponse;
import com.teamplan.task.dto.SelfAssignResponse;
import com.teamplan.task.dto.StatusChangeRequest;
import com.teamplan.task.dto.StatusChangeResponse;
import com.teamplan.task.service.AssignRequestService;
import com.teamplan.task.service.AssigneeService;

import lombok.RequiredArgsConstructor;

/**
 * 담당자 API: 담당자 빼기(E-5), 팀장의 자기 지정(F-6), 담당자별 상태 변경(F-7)
 */
@RestController
@RequiredArgsConstructor
public class AssigneeController {

    private final AssigneeService assigneeService;
    private final AssignRequestService assignRequestService;

    /** E-5 담당자 빼기 → 200 */
    @DeleteMapping("/api/teams/{teamId}/tasks/{taskId}/assignees/{userId}")
    public ResponseEntity<AssignmentStateResponse> removeAssignee(@PathVariable Long teamId, @PathVariable Long taskId,
                                                                  @PathVariable Long userId,
                                                                  @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK)
                .body(assigneeService.removeAssignee(teamId, taskId, userId, loginUserId));
    }

    /** F-6 팀장의 자기 지정 → 200 */
    @PostMapping("/api/teams/{teamId}/tasks/{taskId}/self-assign")
    public ResponseEntity<SelfAssignResponse> selfAssign(@PathVariable Long teamId, @PathVariable Long taskId,
                                                         @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK).body(assignRequestService.selfAssign(teamId, taskId, loginUserId));
    }

    /** F-7 담당자별 상태 변경 → 200 */
    @PatchMapping("/api/teams/{teamId}/tasks/{taskId}/assignees/{userId}/status")
    public ResponseEntity<StatusChangeResponse> changeStatus(@PathVariable Long teamId, @PathVariable Long taskId,
                                                             @PathVariable Long userId,
                                                             @RequestBody StatusChangeRequest request,
                                                             @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK)
                .body(assigneeService.changeStatus(teamId, taskId, userId, loginUserId, request));
    }
}
