package com.teamplan.view.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-6 지금 사용자
 */
@Getter
@AllArgsConstructor
public class TeamMe {

    private Long userId;
    private String role;
}
