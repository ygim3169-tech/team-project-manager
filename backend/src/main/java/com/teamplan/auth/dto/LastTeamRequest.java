package com.teamplan.auth.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * B-2 마지막에 본 팀 저장 요청. teamId는 필수입니다(비어 있으면 Service가 400 VALIDATION_FAILED).
 */
@Getter
@Setter
@NoArgsConstructor
public class LastTeamRequest {

    private Long teamId;
}
