package com.teamplan.view.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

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

    @GetMapping("/api/teams/{teamId}/inbox")
    public ResponseEntity<InboxResponse> getInbox(@PathVariable Long teamId, @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK).body(inboxViewService.getInbox(teamId, loginUserId));
    }
}
