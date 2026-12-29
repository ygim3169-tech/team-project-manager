package com.teamplan.task.dto;

import com.teamplan.task.entity.TaskStatus;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * F-7 담당자별 상태 변경 요청
 */
@Getter
@Setter
@NoArgsConstructor
public class StatusChangeRequest {

    private TaskStatus status;
}
