package com.teamplan.task.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.teamplan.task.dto.OfferAcceptResponse;
import com.teamplan.task.dto.OfferCreateRequest;
import com.teamplan.task.dto.OfferCreateResponse;
import com.teamplan.task.service.AssignOfferService;

import lombok.RequiredArgsConstructor;

/**
 * 배정 제안 API (api-spec E-6~E-8)
 */
@RestController
@RequiredArgsConstructor
public class AssignOfferController {

    private final AssignOfferService assignOfferService;

    /** 지금 사용자. 로그인 단계 전까지 application.yaml의 teamplan.dev-user-id로 정합니다(D6). */
    @Value("${teamplan.dev-user-id}")
    private Long devUserId;

    /** E-6 배정 제안 보내기 → 201 */
    @PostMapping("/api/teams/{teamId}/tasks/{taskId}/offers")
    public ResponseEntity<OfferCreateResponse> sendOffers(@PathVariable Long teamId, @PathVariable Long taskId,
                                                          @RequestBody OfferCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(assignOfferService.sendOffers(teamId, taskId, devUserId, request));
    }

    /** E-7 배정 제안 수락 → 200 */
    @PostMapping("/api/teams/{teamId}/offers/{offerId}/accept")
    public ResponseEntity<OfferAcceptResponse> accept(@PathVariable Long teamId, @PathVariable Long offerId) {
        return ResponseEntity.status(HttpStatus.OK).body(assignOfferService.accept(teamId, offerId, devUserId));
    }

    /** E-8 배정 제안 거절 → 204 */
    @PostMapping("/api/teams/{teamId}/offers/{offerId}/reject")
    public ResponseEntity<Void> reject(@PathVariable Long teamId, @PathVariable Long offerId) {
        assignOfferService.reject(teamId, offerId, devUserId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
