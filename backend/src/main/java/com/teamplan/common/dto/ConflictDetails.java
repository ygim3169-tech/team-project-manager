package com.teamplan.common.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 409 응답의 추가 정보 (api-spec E-6 "해당 ID는 본문 details.userIds에")
 */
@Getter
@AllArgsConstructor
public class ConflictDetails {

    private List<Long> userIds;
}
