package com.teamplan.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 가입 응답 (api-spec A-1 Response 201). 비밀번호·해시는 넣지 않습니다.
 */
@Getter
@AllArgsConstructor
public class SignupResponse {

    private Long userId;
    private String email;
    private String displayName;
    private boolean emailVerified;
    private boolean verificationMailSent;
    private boolean pendingInviteSaved;
}
