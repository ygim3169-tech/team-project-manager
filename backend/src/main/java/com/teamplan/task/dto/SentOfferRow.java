package com.teamplan.task.dto;

import java.time.OffsetDateTime;

import com.teamplan.common.dto.UserRef;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 업무 등록과 함께 보낸 배정 제안 한 건 (api-spec E-1 Response offers[]).
 * 배정 제안은 이번 단계 범위가 아니라서 지금은 항상 빈 목록으로 응답합니다.
 */
@Getter
@AllArgsConstructor
public class SentOfferRow {

    private Long offerId;
    private UserRef user;
    private OffsetDateTime deadline;
}
