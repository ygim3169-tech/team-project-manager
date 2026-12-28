package com.teamplan.task.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 업무 등록 응답 (api-spec E-1 Response 201)
 * task: 새 업무(unassigned=true, status=TODO) / offers: 보낸 배정 제안. 이번 단계에서는 빈 목록
 */
@Getter
@AllArgsConstructor
public class TaskCreateResponse {

    private TaskRow task;
    private List<SentOfferRow> offers;
}
