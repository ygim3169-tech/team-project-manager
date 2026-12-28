package com.teamplan.view.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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

    /** 지금 사용자. 로그인 단계 전까지 application.yaml의 teamplan.dev-user-id로 정합니다(D6). */
    @Value("${teamplan.dev-user-id}")
    private Long devUserId;

    /** D-2 홈 → 200. others=1,5 처럼 쉼표로 구분한 userId 목록을 받습니다. */
    @GetMapping("/api/teams/{teamId}/home")
    public ResponseEntity<HomeResponse> getHome(@PathVariable Long teamId,
                                                @RequestParam(required = false) List<Long> others) {
        HomeResponse response = homeViewService.getHome(teamId, devUserId, others);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
