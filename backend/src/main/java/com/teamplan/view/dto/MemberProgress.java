package com.teamplan.view.dto;

import com.teamplan.common.dto.UserRef;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-3 팀원별 현황 (담당자별 상태 기준)
 */
@Getter
@AllArgsConstructor
public class MemberProgress {

    private UserRef user;
    private int assignedCount;
    private int inProgressCount;
    private int doneCount;
}
