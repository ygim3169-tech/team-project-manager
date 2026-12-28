package com.teamplan.task.dto;

import com.teamplan.common.dto.UserRef;
import com.teamplan.task.entity.TaskStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 업무의 담당자 한 명 (api-spec 0-7 AssigneeRef)
 */
@Getter
@AllArgsConstructor
public class AssigneeRef {

    private UserRef user;
    private TaskStatus status;
    private boolean autoAssigned;
}
