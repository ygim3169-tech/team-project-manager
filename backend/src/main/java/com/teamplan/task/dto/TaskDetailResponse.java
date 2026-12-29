package com.teamplan.task.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.teamplan.common.dto.Due;
import com.teamplan.common.dto.UserRef;
import com.teamplan.task.entity.TaskStatus;
import com.teamplan.view.dto.MyRequest;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * E-2 업무 상세 응답 (E-3 수정 응답도 같은 모양)
 */
@Getter
@AllArgsConstructor
public class TaskDetailResponse {

    private Long taskId;
    private String title;
    private TaskStatus status;
    private boolean unassigned;
    private Due due;
    private UserRef createdBy;
    private String description;
    private OffsetDateTime createdAt;
    private int version;
    private List<DetailAssignee> assignees;
    /** 팀장에게만. 그 밖에는 null */
    private List<SentOfferRow> pendingOffers;
    private MyOfferRef myOffer;
    private MyRequest myRequest;
    private int linkedPendingCount;
    /** 팀장에게만. 그 밖에는 null */
    private List<UserRef> offerableUsers;
    private TaskDetailCan can;
    private OffsetDateTime serverTime;
}
