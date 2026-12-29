package com.teamplan.task.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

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

    /** 지금 사용자. 로그인 단계 전까지 application.yaml의 teamplan.dev-user-id로 정합니다(D6). */
    @Value("${teamplan.dev-user-id}")
    private Long devUserId;

    /** F-1 담당 요청 → 201 */
    @PostMapping("/api/teams/{teamId}/tasks/{taskId}/assign-requests")
    public ResponseEntity<MyRequestResponse> requestAssign(@PathVariable Long teamId, @PathVariable Long taskId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(assignRequestService.requestAssign(teamId, taskId, devUserId));
    }

    /** F-2 담당 요청 취소 → 204 */
    @DeleteMapping("/api/teams/{teamId}/assign-requests/{requestId}")
    public ResponseEntity<Void> cancelRequest(@PathVariable Long teamId, @PathVariable Long requestId) {
        assignRequestService.cancelRequest(teamId, requestId, devUserId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /** F-4 담당 요청 승인 → 200 */
    @PostMapping("/api/teams/{teamId}/assign-requests/{requestId}/approve")
    public ResponseEntity<ApproveResponse> approve(@PathVariable Long teamId, @PathVariable Long requestId) {
        return ResponseEntity.status(HttpStatus.OK).body(assignRequestService.approve(teamId, requestId, devUserId));
    }

    /** F-5 담당 요청 거절 → 204. 본문(사유)은 없어도 됩니다 */
    @PostMapping("/api/teams/{teamId}/assign-requests/{requestId}/reject")
    public ResponseEntity<Void> reject(@PathVariable Long teamId, @PathVariable Long requestId,
                                       @RequestBody(required = false) RejectRequest request) {
        assignRequestService.reject(teamId, requestId, devUserId, request);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
