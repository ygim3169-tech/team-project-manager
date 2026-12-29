package com.teamplan.view.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-1 팀 정보
 */
@Getter
@AllArgsConstructor
public class SummaryTeam {

    private Long teamId;
    private String name;
    private int memberCount;
    private int capacity;
}
