package com.teamplan.task.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * E-2 업무 상세의 버튼 가능 여부 (api-spec 0-8)
 */
@Getter
@AllArgsConstructor
public class TaskDetailCan {

    private boolean edit;
    private boolean delete;
    private boolean request;
    private boolean cancelRequest;
    private boolean selfAssign;
    private boolean offer;
    private boolean refuse;
}
