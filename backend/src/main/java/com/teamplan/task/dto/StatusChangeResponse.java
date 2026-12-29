package com.teamplan.task.dto;

import com.teamplan.task.entity.TaskStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * F-7 담당자별 상태 변경 응답
 */
@Getter
@AllArgsConstructor
public class StatusChangeResponse {

    private AssigneeRef assignee;
    private TaskStatus taskStatus;
}
