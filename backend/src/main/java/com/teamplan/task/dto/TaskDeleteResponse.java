package com.teamplan.task.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * E-4 업무 삭제 응답: 함께 취소한 담당 요청과 배정 제안 수
 */
@Getter
@AllArgsConstructor
public class TaskDeleteResponse {

    private int cancelledCount;
}
