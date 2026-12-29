package com.teamplan.view.dto;

import java.time.OffsetDateTime;

import com.teamplan.common.dto.UserRef;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * F-3 요청함 한 줄. 팀 삭제·내보내기 요청(DELETE_TEAM, KICK_MEMBER)은 팀 운영 단계(L9)에서 추가
 */
@Getter
@AllArgsConstructor
public class InboxItem {

    private String kind;
    private Long requestId;
    private InboxTask task;
    private UserRef target;
    private UserRef requester;
    private OffsetDateTime requestedAt;
    private OffsetDateTime deadline;
    private Integer openTaskCount;
}
