package com.teamplan.view.dto;

import java.time.OffsetDateTime;

import com.teamplan.common.dto.UserRef;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-6 팀원 한 줄. 내보내기 요청·투표(kickVote, myKickRequest)는 팀 운영 단계(L9)에서 채웁니다
 */
@Getter
@AllArgsConstructor
public class TeamMemberRow {

    private UserRef user;
    private String role;
    private OffsetDateTime joinedAt;
    private int openTaskCount;
    private Object kickVote;
    private Object myKickRequest;
    private MemberCan can;
    private String blockedReason;
}
