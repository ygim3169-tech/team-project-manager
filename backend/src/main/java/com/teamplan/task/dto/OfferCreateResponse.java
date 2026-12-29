package com.teamplan.task.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * E-6 배정 제안 보내기 응답 (201)
 */
@Getter
@AllArgsConstructor
public class OfferCreateResponse {

    private List<SentOfferRow> offers;
}
