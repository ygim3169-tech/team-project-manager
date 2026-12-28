package com.teamplan.view.dto;

import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 내 담당 요청 상태 (api-spec D-2 MyRequest).
 * 담당 요청은 이번 단계 범위가 아니라서 홈의 myRequest는 지금 항상 null입니다.
 * status: PENDING / REJECTED / ESCALATED
 */
@Getter
@AllArgsConstructor
public class MyRequest {

    private Long requestId;
    private String status;
    private String rejectReason;
    private OffsetDateTime deadline;
    private Long voteId;
}
