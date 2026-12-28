package com.teamplan.view.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.teamplan.task.dto.TaskRow;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * ③ 담당자 없는 업무 한 줄 (api-spec D-2 UnassignedRow = TaskRow + 아래 필드)
 */
@Getter
@AllArgsConstructor
public class UnassignedRow {

    @JsonUnwrapped
    private TaskRow task;
    private MyRequest myRequest;
    private UnassignedCan can;
}
