package com.teamplan.view.dto;

import com.teamplan.common.dto.Due;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 받은 배정 제안의 업무 요약 (api-spec D-2 OfferRow.task)
 */
@Getter
@AllArgsConstructor
public class OfferTask {

    private Long taskId;
    private String title;
    private Due due;
}
