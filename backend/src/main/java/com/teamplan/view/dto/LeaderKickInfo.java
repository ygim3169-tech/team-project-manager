package com.teamplan.view.dto;

import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-6 팀장 내보내기 현황. 팀장 외 팀원에게만 줍니다(Q10). 요청 기능은 팀장 교체 단계(L10)에서 붙입니다
 */
@Getter
@AllArgsConstructor
public class LeaderKickInfo {

    private boolean requestedByMe;
    private int requestCount;
    private int requiredCount;
    private OffsetDateTime deadline;
    private boolean available;
}
