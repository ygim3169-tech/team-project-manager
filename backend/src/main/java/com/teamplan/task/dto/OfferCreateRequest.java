package com.teamplan.task.dto;

import java.util.List;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * E-6 배정 제안 보내기 요청. 여러 명 가능(Q4)
 */
@Getter
@Setter
@NoArgsConstructor
public class OfferCreateRequest {

    private List<Long> userIds;
}
