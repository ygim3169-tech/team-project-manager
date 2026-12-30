package com.teamplan.view.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.teamplan.view.dto.TeamViewResponse;
import com.teamplan.view.service.TeamViewService;

import lombok.RequiredArgsConstructor;

/**
 * D-6 팀 화면 API → 200
 */
@RestController
@RequiredArgsConstructor
public class TeamViewController {

    private final TeamViewService teamViewService;

    @GetMapping("/api/teams/{teamId}")
    public ResponseEntity<TeamViewResponse> getTeam(@PathVariable Long teamId, @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK).body(teamViewService.getTeam(teamId, loginUserId));
    }
}
