package com.teamplan.activity.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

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

    /** D-5 활동 기록 → 200. category는 TASK / TEAM, 비우면 전체 */
    @GetMapping("/api/teams/{teamId}/activity")
    public ResponseEntity<ActivityResponse> getActivity(@PathVariable Long teamId,
                                                        @RequestParam(required = false) Long cursor,
                                                        @RequestParam(required = false) Integer size,
                                                        @RequestParam(required = false) ActivityCategory category,
                                                        @AuthenticationPrincipal Jwt jwt) {
        Long loginUserId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.OK)
                .body(activityViewService.getActivity(teamId, loginUserId, cursor, size, category));
    }
}
