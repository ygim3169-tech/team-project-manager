package com.teamplan.view.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.teamplan.view.dto.HomeResponse;
import com.teamplan.view.service.HomeViewService;

import lombok.RequiredArgsConstructor;

/**
 * 홈 화면 조회 API
 */
@RestController
@RequiredArgsConstructor
public class HomeController {

    private final HomeViewService homeViewService;

    /** D-2 홈 → 200. others=1,5 처럼 쉼표로 구분한 userId 목록을 받습니다. */
    @GetMapping("/api/teams/{teamId}/home")
    public ResponseEntity<HomeResponse> getHome(@PathVariable Long teamId,
                                                @RequestParam(required = false) List<Long> others,
                                                @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        HomeResponse response = homeViewService.getHome(teamId, loginUserId, others);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
