package com.teamplan.common.dto;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 마감일과 그 표시 (api-spec 0-7 Due). KstClock.toDue로 만듭니다.
 */
@Getter
@AllArgsConstructor
public class Due {

    private LocalDate dueDate;
    private String dueLabel;
    private DueLevel dueLevel;
}
