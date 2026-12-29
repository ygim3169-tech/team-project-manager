package com.teamplan.task.dto;

import com.teamplan.task.entity.TaskStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * E-5 담당자 빼기 응답: 다시 계산한 업무 상태
 */
@Getter
@AllArgsConstructor
public class AssignmentStateResponse {

    private TaskStatus taskStatus;
    private boolean unassigned;
}
