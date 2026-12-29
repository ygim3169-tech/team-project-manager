package com.teamplan.view.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-6 팀 정보. taskCount는 삭제되지 않은 업무 수
 */
@Getter
@AllArgsConstructor
public class TeamInfo {

    private Long teamId;
    private String name;
    private int memberCount;
    private int capacity;
    private int taskCount;
}
