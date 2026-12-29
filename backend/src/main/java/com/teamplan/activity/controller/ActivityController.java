package com.teamplan.activity.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.teamplan.activity.dto.ActivityResponse;
import com.teamplan.activity.entity.ActivityCategory;
import com.teamplan.activity.service.ActivityViewService;

import lombok.RequiredArgsConstructor;

/**
 * 활동 기록 API (api-spec D-5)
 */
@RestController
@RequiredArgsConstructor
public class ActivityController {

    private final ActivityViewService activityViewService;

    /** 지금 사용자. 로그인 단계 전까지 application.yaml의 teamplan.dev-user-id로 정합니다(D6). */
    @Value("${teamplan.dev-user-id}")
    private Long devUserId;

    /** D-5 활동 기록 → 200. category는 TASK / TEAM, 비우면 전체 */
    @GetMapping("/api/teams/{teamId}/activity")
    public ResponseEntity<ActivityResponse> getActivity(@PathVariable Long teamId,
                                                        @RequestParam(required = false) Long cursor,
                                                        @RequestParam(required = false) Integer size,
                                                        @RequestParam(required = false) ActivityCategory category) {
        return ResponseEntity.status(HttpStatus.OK)
                .body(activityViewService.getActivity(teamId, devUserId, cursor, size, category));
    }
}
