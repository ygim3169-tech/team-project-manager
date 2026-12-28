package com.teamplan.view.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.teamplan.task.dto.TaskRow;
import com.teamplan.task.entity.TaskStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * ② 내 업무 한 줄 (api-spec D-2 MyTaskRow = TaskRow + 아래 필드).
 * @JsonUnwrapped로 TaskRow의 필드를 같은 높이에 펼쳐서 보냅니다.
 */
@Getter
@AllArgsConstructor
public class MyTaskRow {

    @JsonUnwrapped
    private TaskRow task;
    private TaskStatus myStatus;
    private boolean autoAssigned;
    private MyTaskCan can;
}
