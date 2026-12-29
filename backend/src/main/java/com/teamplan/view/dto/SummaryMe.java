package com.teamplan.view.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-1 지금 사용자
 */
@Getter
@AllArgsConstructor
public class SummaryMe {

    private Long userId;
    private String displayName;
    private String role;
}
