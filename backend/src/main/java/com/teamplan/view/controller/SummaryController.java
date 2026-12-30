package com.teamplan.view.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.teamplan.view.dto.SummaryResponse;
import com.teamplan.view.service.SummaryService;

import lombok.RequiredArgsConstructor;

/**
 * D-1 배너·배지 API → 200
 */
@RestController
@RequiredArgsConstructor
public class SummaryController {

    private final SummaryService summaryService;

    @GetMapping("/api/teams/{teamId}/summary")
    public ResponseEntity<SummaryResponse> getSummary(@PathVariable Long teamId, @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK).body(summaryService.getSummary(teamId, loginUserId));
    }
}
