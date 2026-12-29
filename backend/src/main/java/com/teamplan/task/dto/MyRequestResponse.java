package com.teamplan.task.dto;

import com.teamplan.view.dto.MyRequest;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * F-1 담당 요청 응답 (201)
 */
@Getter
@AllArgsConstructor
public class MyRequestResponse {

    private MyRequest myRequest;
}
