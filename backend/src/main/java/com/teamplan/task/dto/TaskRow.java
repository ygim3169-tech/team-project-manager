package com.teamplan.task.dto;

import java.util.List;

import com.teamplan.common.dto.Due;
import com.teamplan.common.dto.UserRef;
import com.teamplan.task.entity.TaskStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 목록의 업무 한 줄 (api-spec 0-7 TaskRow). TaskService.toTaskRow로 만듭니다.
 */
@Getter
@AllArgsConstructor
public class TaskRow {

    private Long taskId;
    private String title;
    private TaskStatus status;
    private boolean unassigned;
    private Due due;
    private List<AssigneeRef> assignees;
    private UserRef createdBy;
}
