package com.teamplan.task.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.teamplan.task.dto.OfferCreateRequest;
import com.teamplan.task.dto.OfferCreateResponse;
import com.teamplan.task.service.AssignOfferService;

/**
 * 팀원(이서준, userId 2) 입장의 L2~L7 API 확인.
 * 가상 데이터 업무 ID: 1 인터뷰 질문지(이서준) / 2 자료 조사(이서준·박하은) / 3 설문 문항(이서준, 자동 배정)
 * 5~8 담당자 없는 업무 / 9 회의록(정유나) / 15 다른 팀 업무
 * 테스트마다 가상 데이터를 처음 상태로 되돌립니다.
 */
@SpringBootTest(properties = "teamplan.dev-user-id=2")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/reset-test-data.sql", config = @SqlConfig(encoding = "UTF-8"))
class MemberTaskApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AssignOfferService assignOfferService;

    // ----- E-2 업무 상세 -----

    @Test
    void 업무_상세는_담당자_버튼과_권한을_준다() throws Exception {
        mockMvc.perform(get("/api/teams/1/tasks/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("자료 조사 보고서"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.assignees", hasSize(2)))
                .andExpect(jsonPath("$.assignees[0].can.changeStatus").value(true))
                .andExpect(jsonPath("$.assignees[1].can.changeStatus").value(false))
                .andExpect(jsonPath("$.can.edit").value(true))
                .andExpect(jsonPath("$.can.delete").value(false))
                .andExpect(jsonPath("$.pendingOffers").value(nullValue()))
                .andExpect(jsonPath("$.offerableUsers").value(nullValue()));
    }

    @Test
    void 다른_팀_업무_상세는_404() throws Exception {
        mockMvc.perform(get("/api/teams/1/tasks/15"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // ----- E-3 업무 수정 -----

    @Test
    void 업무_수정은_version이_맞을_때만_되고_틀리면_409() throws Exception {
        mockMvc.perform(patch("/api/teams/1/tasks/2").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  자료 조사 보고서 v2  \",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("자료 조사 보고서 v2"))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(patch("/api/teams/1/tasks/2").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"늦게 보낸 수정\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"))
                .andExpect(jsonPath("$.message").value("다른 사람이 먼저 고쳤습니다. 최신 내용을 다시 불러옵니다."));
    }

    @Test
    void 업무_수정에서_null을_보내면_설명과_마감일을_지운다() throws Exception {
        mockMvc.perform(patch("/api/teams/1/tasks/2").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":null,\"dueDate\":null,\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("자료 조사 보고서"))
                .andExpect(jsonPath("$.due.dueDate").value(nullValue()));
    }

    @Test
    void 업무_수정_입력_오류는_400() throws Exception {
        mockMvc.perform(patch("/api/teams/1/tasks/2").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \",\"dueDate\":\"2020-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
                .andExpect(jsonPath("$.fieldErrors[1].code").value("PAST_DATE"))
                .andExpect(jsonPath("$.fieldErrors[2].field").value("version"));
    }

    @Test
    void 등록자도_담당자도_아닌_업무는_수정_403() throws Exception {
        mockMvc.perform(patch("/api/teams/1/tasks/9").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"남의 업무\",\"version\":0}"))
                .andExpect(status().isForbidden());
    }

    // ----- E-4 업무 삭제, E-5 담당자 빼기: 팀원은 못 함 -----

    @Test
    void 팀원은_남이_등록한_업무를_삭제할_수_없다() throws Exception {
        mockMvc.perform(delete("/api/teams/1/tasks/2"))
                .andExpect(status().isForbidden());
    }

    @Test
    void 팀원은_담당자를_뺄_수_없다() throws Exception {
        mockMvc.perform(delete("/api/teams/1/tasks/2/assignees/3"))
                .andExpect(status().isForbidden());
    }

    // ----- F-1, F-2 담당 요청과 취소 -----

    @Test
    void 담당_요청과_취소가_홈에_반영된다() throws Exception {
        mockMvc.perform(post("/api/teams/1/tasks/6/assign-requests"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.myRequest.status").value("PENDING"))
                .andExpect(jsonPath("$.myRequest.requestId").value(1));

        mockMvc.perform(post("/api/teams/1/tasks/6/assign-requests"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_PENDING"));

        mockMvc.perform(get("/api/teams/1/home"))
                .andExpect(jsonPath("$.unassigned[?(@.taskId == 6)].myRequest.status").value("PENDING"))
                .andExpect(jsonPath("$.unassigned[?(@.taskId == 6)].can.request").value(false))
                .andExpect(jsonPath("$.unassigned[?(@.taskId == 6)].can.cancelRequest").value(true));

        mockMvc.perform(delete("/api/teams/1/assign-requests/1"))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/teams/1/assign-requests/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_HANDLED"));

        mockMvc.perform(get("/api/teams/1/home"))
                .andExpect(jsonPath("$.unassigned[?(@.taskId == 6)].can.request").value(true));
    }

    @Test
    void 이미_담당자인_업무는_요청_409() throws Exception {
        mockMvc.perform(post("/api/teams/1/tasks/1/assign-requests"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_ASSIGNEE"));
    }

    @Test
    void 팀원은_요청함과_내가_맡기를_쓸_수_없다() throws Exception {
        mockMvc.perform(get("/api/teams/1/inbox")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/teams/1/tasks/5/self-assign")).andExpect(status().isForbidden());
    }

    // ----- F-7 담당자별 상태 변경과 D-5 활동 기록 -----

    @Test
    void 내_상태를_바꾸면_업무_상태를_다시_계산하고_기록한다() throws Exception {
        mockMvc.perform(patch("/api/teams/1/tasks/3/assignees/2/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.taskStatus").value("IN_PROGRESS"));

        mockMvc.perform(get("/api/teams/1/activity?size=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].eventType").value("STATUS_CHANGED"))
                .andExpect(jsonPath("$.items[0].actor.userId").value(2))
                .andExpect(jsonPath("$.items[0].onBehalfOf").value(nullValue()))
                .andExpect(jsonPath("$.items[0].detail.from").value("TODO"))
                .andExpect(jsonPath("$.items[0].detail.to").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.nextCursor").isNumber());
    }

    @Test
    void 남의_담당_건_상태는_바꿀_수_없고_잘못된_값은_400() throws Exception {
        mockMvc.perform(patch("/api/teams/1/tasks/2/assignees/3/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/teams/1/tasks/3/assignees/2/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DOING\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("status"));
    }

    @Test
    void 활동_기록_size_범위_밖은_400() throws Exception {
        mockMvc.perform(get("/api/teams/1/activity?size=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].code").value("OUT_OF_RANGE"));
    }

    @Test
    void 활동_기록은_cursor로_이어서_받는다() throws Exception {
        mockMvc.perform(get("/api/teams/1/activity?size=10"))
                .andExpect(jsonPath("$.items", hasSize(10)))
                .andExpect(jsonPath("$.nextCursor").isNumber());
    }

    // ----- E-7, E-8 배정 제안 수락·거절 (제안은 팀장 김민지가 서비스로 보냄) -----

    @Test
    void 받은_배정_제안이_홈과_배너에_보이고_수락하면_내_업무가_된다() throws Exception {
        Long offerId = sendOfferFromLeader(6L);

        mockMvc.perform(get("/api/teams/1/home"))
                .andExpect(jsonPath("$.offers", hasSize(1)))
                .andExpect(jsonPath("$.offers[0].task.taskId").value(6))
                .andExpect(jsonPath("$.offers[0].offeredBy.userId").value(1))
                .andExpect(jsonPath("$.unassigned[?(@.taskId == 6)]", hasSize(0)));
        mockMvc.perform(get("/api/teams/1/summary"))
                .andExpect(jsonPath("$.banners[0].type").value("OFFER"))
                .andExpect(jsonPath("$.banners[0].count").value(1));

        mockMvc.perform(post("/api/teams/1/offers/" + offerId + "/accept"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(6))
                .andExpect(jsonPath("$.myStatus").value("TODO"));
        mockMvc.perform(post("/api/teams/1/offers/" + offerId + "/accept"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_HANDLED"));

        mockMvc.perform(get("/api/teams/1/home"))
                .andExpect(jsonPath("$.offers", hasSize(0)))
                .andExpect(jsonPath("$.mine[?(@.taskId == 6)]", hasSize(1)));
    }

    @Test
    void 배정_제안을_거절하면_업무는_그대로다() throws Exception {
        Long offerId = sendOfferFromLeader(6L);
        mockMvc.perform(post("/api/teams/1/offers/" + offerId + "/reject"))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/teams/1/home"))
                .andExpect(jsonPath("$.offers", hasSize(0)))
                .andExpect(jsonPath("$.unassigned[?(@.taskId == 6)]", hasSize(1)));
    }

    // ----- D-1, D-3, D-6 -----

    @Test
    void 배너_대시보드_팀_화면을_팀원_기준으로_준다() throws Exception {
        mockMvc.perform(get("/api/teams/1/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.me.role").value("MEMBER"))
                .andExpect(jsonPath("$.team.memberCount").value(5))
                .andExpect(jsonPath("$.badges.inbox").value(nullValue()));

        mockMvc.perform(get("/api/teams/1/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members", hasSize(5)))
                .andExpect(jsonPath("$.summary.overdueCount").value(1));
        mockMvc.perform(get("/api/teams/1/dashboard?member=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filterMember.userId").value(2))
                .andExpect(jsonPath("$.summary.trackedTaskCount").value(4));
        mockMvc.perform(get("/api/teams/1/dashboard?member=7"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/teams/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.me.role").value("MEMBER"))
                .andExpect(jsonPath("$.members[0].role").value("LEADER"))
                .andExpect(jsonPath("$.leaderKick.requiredCount").value(3))
                .andExpect(jsonPath("$.can.leave").value(true));
    }

    private Long sendOfferFromLeader(Long taskId) {
        OfferCreateRequest request = new OfferCreateRequest();
        List<Long> userIds = new ArrayList<>();
        userIds.add(2L);
        request.setUserIds(userIds);
        OfferCreateResponse response = assignOfferService.sendOffers(1L, taskId, 1L, request);
        return response.getOffers().get(0).getOfferId();
    }
}
