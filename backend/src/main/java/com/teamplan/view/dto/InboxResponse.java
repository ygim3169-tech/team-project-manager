package com.teamplan.view.dto;

import java.time.OffsetDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * F-3 요청함 응답 (팀장 전용)
 */
@Getter
@AllArgsConstructor
public class InboxResponse {

    private List<InboxItem> items;
    private OffsetDateTime serverTime;
}
