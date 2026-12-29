package com.teamplan.activity.dto;

import java.time.OffsetDateTime;
import java.util.Map;

import com.teamplan.activity.entity.ActivityCategory;
import com.teamplan.activity.entity.ActivityEventType;
import com.teamplan.common.dto.UserRef;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-5 활동 기록 한 줄. 대상자(target)와 투표(vote)는 팀 운영·투표 단계에서 채웁니다.
 */
@Getter
@AllArgsConstructor
public class ActivityItem {

    private Long logId;
    private OffsetDateTime createdAt;
    private ActivityCategory category;
    private ActivityEventType eventType;
    private UserRef actor;
    private UserRef onBehalfOf;
    private ActivityTaskRef task;
    private UserRef target;
    private Object vote;
    private Map<String, String> detail;
}
