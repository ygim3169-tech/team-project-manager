package com.teamplan.view.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * ② 내 업무의 버튼 가능 여부 (api-spec D-2 MyTaskRow.can)
 * refuse: [거부] 버튼. 자동 배정으로 받은 건일 때 true
 */
@Getter
@AllArgsConstructor
public class MyTaskCan {

    private boolean refuse;
}
