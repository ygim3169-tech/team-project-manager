package com.teamplan.view.dto;

import com.teamplan.common.dto.DueLevel;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-3 대시보드 요약
 */
@Getter
@AllArgsConstructor
public class DashboardSummary {

    private int trackedTaskCount;
    private int doneTaskCount;
    private Integer progressRate;
    private int inProgressCount;
    private int dueSoonCount;
    private DueLevel dueSoonLevel;
    private int overdueCount;
}
