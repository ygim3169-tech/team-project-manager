package com.teamplan.auth.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.teamplan.auth.dto.LastTeamRequest;
import com.teamplan.auth.service.MeService;

import lombok.RequiredArgsConstructor;

/**
 * B-2 마지막에 본 팀 저장 → 204. Access 토큰이 필요합니다(SecurityConfig의 anyRequest().authenticated()).
 */
@RestController
@RequiredArgsConstructor
public class MeController {

    private final MeService meService;

    @PutMapping("/api/me/last-team")
    public ResponseEntity<Void> saveLastTeam(@AuthenticationPrincipal Jwt jwt, @RequestBody LastTeamRequest request) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        meService.saveLastTeam(loginUserId, request);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
