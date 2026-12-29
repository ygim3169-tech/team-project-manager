package com.teamplan.view.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-6 팀 운영 버튼 가능 여부
 */
@Getter
@AllArgsConstructor
public class TeamCan {

    private boolean startElection;
    private boolean deleteTeam;
    private boolean leave;
}
