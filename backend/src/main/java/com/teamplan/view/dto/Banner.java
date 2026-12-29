package com.teamplan.view.dto;

import java.time.OffsetDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * D-1 배너 한 줄 (OFFER / INBOX / VOTE / ELECTION / NO_LEADER)
 */
@Getter
@AllArgsConstructor
public class Banner {

    private String type;
    private Integer count;
    private OffsetDateTime deadline;
    private String electionPhase;
}
