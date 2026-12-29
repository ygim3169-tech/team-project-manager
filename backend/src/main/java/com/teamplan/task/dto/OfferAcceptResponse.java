package com.teamplan.task.dto;

import com.teamplan.task.entity.TaskStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * E-7 배정 제안 수락 응답
 */
@Getter
@AllArgsConstructor
public class OfferAcceptResponse {

    private Long taskId;
    private TaskStatus myStatus;
}
