package com.teamplan.view.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * F-3 요청함 항목의 업무
 */
@Getter
@AllArgsConstructor
public class InboxTask {

    private Long taskId;
    private String title;
}
