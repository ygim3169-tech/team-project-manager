package com.teamplan.view.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.teamplan.common.dto.UserRef;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-6 팀 화면 응답. deleteRequest, election은 해당 기능 단계(L9, L10) 전이라 null입니다
 */
@Getter
@AllArgsConstructor
public class TeamViewResponse {

    private TeamInfo team;
    private TeamMe me;
    private UserRef leader;
    private List<TeamMemberRow> members;
    private Object deleteRequest;
    private LeaderKickInfo leaderKick;
    private Object election;
    private TeamCan can;
    private boolean soleMember;
    private String leaveBlockedReason;
    private OffsetDateTime serverTime;
}
