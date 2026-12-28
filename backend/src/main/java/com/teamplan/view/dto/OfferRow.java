package com.teamplan.view.dto;

import java.time.OffsetDateTime;

import com.teamplan.common.dto.UserRef;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * ① 받은 배정 제안 한 건 (api-spec D-2 OfferRow).
 * 배정 제안은 이번 단계 범위가 아니라서 홈의 offers는 지금 항상 빈 목록입니다.
 */
@Getter
@AllArgsConstructor
public class OfferRow {

    private Long offerId;
    private OfferTask task;
    private UserRef offeredBy;
    private OffsetDateTime deadline;
}
