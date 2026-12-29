package com.teamplan.task.dto;

import java.time.OffsetDateTime;

import com.teamplan.common.dto.UserRef;
import com.teamplan.task.entity.TaskStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * E-2 담당자 한 명 (AssigneeRef + 담당 시작 시각, 버튼 가능 여부)
 */
@Getter
@AllArgsConstructor
public class DetailAssignee {

    private UserRef user;
    private TaskStatus status;
    private boolean autoAssigned;
    private OffsetDateTime assignedAt;
    private AssigneeCan can;
}
