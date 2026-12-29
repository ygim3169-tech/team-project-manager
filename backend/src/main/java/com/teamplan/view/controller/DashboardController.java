package com.teamplan.view.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.teamplan.view.dto.DashboardResponse;
import com.teamplan.view.service.DashboardViewService;

import lombok.RequiredArgsConstructor;

/**
 * D-3 대시보드 API → 200. member를 주면 그 사람이 담당한 업무 기준
 */
@RestController
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardViewService dashboardViewService;

    /** 지금 사용자. 로그인 단계 전까지 application.yaml의 teamplan.dev-user-id로 정합니다(D6). */
    @Value("${teamplan.dev-user-id}")
    private Long devUserId;

    @GetMapping("/api/teams/{teamId}/dashboard")
    public ResponseEntity<DashboardResponse> getDashboard(@PathVariable Long teamId,
                                                          @RequestParam(required = false) Long member) {
        return ResponseEntity.status(HttpStatus.OK).body(dashboardViewService.getDashboard(teamId, devUserId, member));
    }
}
