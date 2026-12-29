package com.teamplan.task.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * F-5 담당 요청 거절 요청. 사유는 선택 입력, 200자까지
 */
@Getter
@Setter
@NoArgsConstructor
public class RejectRequest {

    private String rejectReason;
}
