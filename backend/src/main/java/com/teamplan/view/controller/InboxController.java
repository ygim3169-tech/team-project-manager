package com.teamplan.view.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.teamplan.view.dto.InboxResponse;
import com.teamplan.view.service.InboxViewService;

import lombok.RequiredArgsConstructor;

/**
 * F-3 요청함 API (팀장 전용) → 200
 */
@RestController
@RequiredArgsConstructor
public class InboxController {

    private final InboxViewService inboxViewService;

    /** 지금 사용자. 로그인 단계 전까지 application.yaml의 teamplan.dev-user-id로 정합니다(D6). */
    @Value("${teamplan.dev-user-id}")
    private Long devUserId;

    @GetMapping("/api/teams/{teamId}/inbox")
    public ResponseEntity<InboxResponse> getInbox(@PathVariable Long teamId) {
        return ResponseEntity.status(HttpStatus.OK).body(inboxViewService.getInbox(teamId, devUserId));
    }
}
