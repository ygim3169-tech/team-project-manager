package com.teamplan.task.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * E-2 담당자 한 명에 대한 버튼 가능 여부
 */
@Getter
@AllArgsConstructor
public class AssigneeCan {

    private boolean changeStatus;
    private boolean remove;
}
