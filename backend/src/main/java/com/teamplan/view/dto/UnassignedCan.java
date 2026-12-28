package com.teamplan.view.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * ③ 담당자 없는 업무의 버튼 가능 여부 (api-spec D-2 UnassignedRow.can)
 * request: [담당 요청] 팀장 외 팀원 / cancelRequest: [요청 취소] / selfAssign: [내가 맡기] 팀장
 */
@Getter
@AllArgsConstructor
public class UnassignedCan {

    private boolean request;
    private boolean cancelRequest;
    private boolean selfAssign;
}
