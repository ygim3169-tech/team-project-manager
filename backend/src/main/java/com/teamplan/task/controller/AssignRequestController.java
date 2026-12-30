package com.teamplan.task.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.teamplan.task.dto.ApproveResponse;
import com.teamplan.task.dto.MyRequestResponse;
import com.teamplan.task.dto.RejectRequest;
import com.teamplan.task.service.AssignRequestService;

import lombok.RequiredArgsConstructor;

/**
 * 담당 요청 API (api-spec F-1, F-2, F-4, F-5)
 */
@RestController
@RequiredArgsConstructor
public class AssignRequestController {

    private final AssignRequestService assignRequestService;

    /** F-1 담당 요청 → 201 */
    @PostMapping("/api/teams/{teamId}/tasks/{taskId}/assign-requests")
    public ResponseEntity<MyRequestResponse> requestAssign(@PathVariable Long teamId, @PathVariable Long taskId,
                                                           @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(assignRequestService.requestAssign(teamId, taskId, loginUserId));
    }

    /** F-2 담당 요청 취소 → 204 */
    @DeleteMapping("/api/teams/{teamId}/assign-requests/{requestId}")
    public ResponseEntity<Void> cancelRequest(@PathVariable Long teamId, @PathVariable Long requestId,
                                              @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        assignRequestService.cancelRequest(teamId, requestId, loginUserId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /** F-4 담당 요청 승인 → 200 */
    @PostMapping("/api/teams/{teamId}/assign-requests/{requestId}/approve")
    public ResponseEntity<ApproveResponse> approve(@PathVariable Long teamId, @PathVariable Long requestId,
                                                   @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK).body(assignRequestService.approve(teamId, requestId, loginUserId));
    }

    /** F-5 담당 요청 거절 → 204. 본문(사유)은 없어도 됩니다 */
    @PostMapping("/api/teams/{teamId}/assign-requests/{requestId}/reject")
    public ResponseEntity<Void> reject(@PathVariable Long teamId, @PathVariable Long requestId,
                                       @RequestBody(required = false) RejectRequest request,
                                       @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        assignRequestService.reject(teamId, requestId, loginUserId, request);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
