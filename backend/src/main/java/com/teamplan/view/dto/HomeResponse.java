package com.teamplan.view.dto;

import java.time.OffsetDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 홈 응답 (api-spec D-2 Response 200)
 */
@Getter
@AllArgsConstructor
public class HomeResponse {

    private boolean empty;
    private List<OfferRow> offers;
    private List<MyTaskRow> mine;
    private List<UnassignedRow> unassigned;
    private OthersGroup others;
    private OffsetDateTime serverTime;
}
