package com.teamplan.auth.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 가입 요청 (api-spec A-1 Request Body).
 * 검증(앞뒤 공백 제거, 형식, 길이)은 api-spec 0-6의 오류 code를 그대로 주려고 Service에서 합니다.
 * inviteToken은 초대 기능(pending_invite) 전이라 받기만 하고 쓰지 않습니다(명세: 유효하지 않으면 무시, 가입은 진행).
 */
@Getter
@Setter
@NoArgsConstructor
public class SignupRequest {

    private String email;
    private String password;
    private String displayName;
    private String inviteToken;
}
