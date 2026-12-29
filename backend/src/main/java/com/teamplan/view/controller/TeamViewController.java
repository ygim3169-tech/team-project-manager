package com.teamplan.view.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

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

    /** 지금 사용자. 로그인 단계 전까지 application.yaml의 teamplan.dev-user-id로 정합니다(D6). */
    @Value("${teamplan.dev-user-id}")
    private Long devUserId;

    @GetMapping("/api/teams/{teamId}")
    public ResponseEntity<TeamViewResponse> getTeam(@PathVariable Long teamId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamViewService.getTeam(teamId, devUserId));
    }
}
