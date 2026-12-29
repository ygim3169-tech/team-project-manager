package com.teamplan.task.dto;

import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * E-2 내가 받은 대기 중 배정 제안
 */
@Getter
@AllArgsConstructor
public class MyOfferRef {

    private Long offerId;
    private OffsetDateTime deadline;
}
