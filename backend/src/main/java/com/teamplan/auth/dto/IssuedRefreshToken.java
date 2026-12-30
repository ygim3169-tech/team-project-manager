package com.teamplan.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 새로 만든 Refresh 토큰 원문과 주인. 원문은 Controller가 쿠키에 넣을 때만 쓰고 저장·로그에 남기지 않습니다.
 */
@Getter
@AllArgsConstructor
public class IssuedRefreshToken {

    private Long userId;
    private String value;
}
