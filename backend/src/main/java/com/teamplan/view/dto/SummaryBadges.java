package com.teamplan.view.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-1 탭 배지. inbox는 팀장이 아니면 null
 */
@Getter
@AllArgsConstructor
public class SummaryBadges {

    private Integer inbox;
    private String inboxLevel;
    private int votes;
    private String votesLevel;
}
