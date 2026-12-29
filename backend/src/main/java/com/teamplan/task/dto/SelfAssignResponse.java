package com.teamplan.task.dto;

import com.teamplan.task.entity.TaskStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * F-6 팀장의 자기 지정 응답
 */
@Getter
@AllArgsConstructor
public class SelfAssignResponse {

    private Long taskId;
    private TaskStatus myStatus;
    private boolean unassigned;
}
