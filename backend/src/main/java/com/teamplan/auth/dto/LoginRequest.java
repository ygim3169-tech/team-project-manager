package com.teamplan.auth.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 로그인 요청 (api-spec A-2 Request Body). 빈 값 검사는 Service에서 합니다.
 */
@Getter
@Setter
@NoArgsConstructor
public class LoginRequest {

    private String email;
    private String password;
}
