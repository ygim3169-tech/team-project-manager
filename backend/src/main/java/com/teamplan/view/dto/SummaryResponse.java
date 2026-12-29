package com.teamplan.view.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.teamplan.common.dto.UserRef;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-1 배너·배지 응답
 */
@Getter
@AllArgsConstructor
public class SummaryResponse {

    private SummaryTeam team;
    private SummaryMe me;
    private UserRef leader;
    private SummaryBadges badges;
    private List<Banner> banners;
    private OffsetDateTime serverTime;
}
