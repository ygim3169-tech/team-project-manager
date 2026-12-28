package com.teamplan.common.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 사람 한 명 (api-spec 0-7 UserRef).
 * left: 지금 이 팀의 ACTIVE 팀원이 아니면 true. 화면은 "(탈퇴한 팀원)"을 덧붙입니다.
 */
@Getter
@AllArgsConstructor
public class UserRef {

    private Long userId;
    private String displayName;
    private boolean left;
}
