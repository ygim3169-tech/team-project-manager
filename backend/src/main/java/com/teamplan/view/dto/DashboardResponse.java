package com.teamplan.view.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.teamplan.common.dto.UserRef;
import com.teamplan.task.dto.TaskRow;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-3 대시보드 응답
 */
@Getter
@AllArgsConstructor
public class DashboardResponse {

    private UserRef filterMember;
    private DashboardSummary summary;
    private List<MemberProgress> members;
    private List<TaskRow> dueSoon;
    private List<TaskRow> overdue;
    private OffsetDateTime serverTime;
}
