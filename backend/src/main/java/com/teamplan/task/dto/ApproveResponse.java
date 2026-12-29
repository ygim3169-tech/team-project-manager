package com.teamplan.task.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * F-4 담당 요청 승인 응답
 */
@Getter
@AllArgsConstructor
public class ApproveResponse {

    private Long taskId;
    private AssigneeRef assignee;
}
