package com.teamplan.auth.dto;

import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 내 정보 Me (api-spec A-5). 로그인 응답의 me에도 같은 모양으로 들어갑니다.
 * pendingInviteTeamName은 초대 기억(pending_invite) 기능 전이라 항상 null입니다.
 */
@Getter
@AllArgsConstructor
public class MeResponse {

    private Long userId;
    private String email;
    private String displayName;
    private boolean emailVerified;
    private Long lastTeamId;
    private boolean lastTeamLost;
    private String pendingInviteTeamName;
    private OffsetDateTime serverTime;
}
