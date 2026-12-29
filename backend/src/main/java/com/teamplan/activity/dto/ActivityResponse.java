package com.teamplan.activity.dto;

import java.time.OffsetDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-5 활동 기록 응답. nextCursor가 null이면 더 없습니다.
 */
@Getter
@AllArgsConstructor
public class ActivityResponse {

    private List<ActivityItem> items;
    private Long nextCursor;
    private OffsetDateTime serverTime;
}
