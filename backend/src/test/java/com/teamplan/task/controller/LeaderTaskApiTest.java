package com.teamplan.task.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.teamplan.support.LoggedInMockMvc;
import com.teamplan.task.service.AssignRequestService;
import com.teamplan.view.dto.MyRequest;

/**
 * 팀장(김민지, userId 1) 입장의 L2~L7 API 확인.
 * 팀원의 담당 요청은 서비스로 직접 만듭니다(지금 사용자가 서버 설정 하나로 고정되기 때문).
 * 테스트마다 가상 데이터를 처음 상태로 되돌립니다.
 */
@SpringBootTest(properties = "test.login-user-id=1")
@AutoConfigureMockMvc
@Import(LoggedInMockMvc.class)
@ActiveProfiles("test")
@Sql(scripts = "/db/reset-test-data.sql", config = @SqlConfig(encoding = "UTF-8"))
class LeaderTaskApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AssignRequestService assignRequestService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // ----- F-3 요청함, F-4 승인, D-1 배지 -----

    @Test
    void 요청함에서_승인하면_담당자가_되고_다시_승인하면_409() throws Exception {
        Long requestId = assignRequestService.requestAssign(1L, 6L, 2L).getMyRequest().getRequestId();

        mockMvc.perform(get("/api/teams/1/inbox"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].kind").value("ASSIGN_REQUEST"))
                .andExpect(jsonPath("$.items[0].task.title").value("참고 문헌 정리"))
                .andExpect(jsonPath("$.items[0].requester.userId").value(2));
        mockMvc.perform(get("/api/teams/1/summary"))
                .andExpect(jsonPath("$.me.role").value("LEADER"))
                .andExpect(jsonPath("$.badges.inbox").value(1))
                .andExpect(jsonPath("$.badges.inboxLevel").value("PURPLE"))
                .andExpect(jsonPath("$.banners[0].type").value("INBOX"));

        mockMvc.perform(post("/api/teams/1/assign-requests/" + requestId + "/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value(6))
                .andExpect(jsonPath("$.assignee.user.userId").value(2))
                .andExpect(jsonPath("$.assignee.status").value("TODO"));
        mockMvc.perform(post("/api/teams/1/assign-requests/" + requestId + "/approve"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_HANDLED"));

        mockMvc.perform(get("/api/teams/1/tasks/6"))
                .andExpect(jsonPath("$.unassigned").value(false))
                .andExpect(jsonPath("$.assignees[0].user.userId").value(2));
        mockMvc.perform(get("/api/teams/1/inbox"))
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    // ----- F-5 거절 -----

    @Test
    void 거절_사유는_200자까지이고_거절하면_요청자에게_사유가_보인다() throws Exception {
        Long requestId = assignRequestService.requestAssign(1L, 6L, 2L).getMyRequest().getRequestId();
        String tooLong = "가".repeat(201);

        mockMvc.perform(post("/api/teams/1/assign-requests/" + requestId + "/reject")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rejectReason\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].code").value("TOO_LONG"));
        mockMvc.perform(post("/api/teams/1/assign-requests/" + requestId + "/reject")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rejectReason\":\"이미 박하은 님이 하기로 했어요\"}"))
                .andExpect(status().isNoContent());

        MyRequest myRequest = assignRequestService.findMyRequest(6L, 2L);
        org.junit.jupiter.api.Assertions.assertEquals("REJECTED", myRequest.getStatus());
        org.junit.jupiter.api.Assertions.assertEquals("이미 박하은 님이 하기로 했어요", myRequest.getRejectReason());
    }

    @Test
    void 사유_없이도_거절할_수_있다() throws Exception {
        Long requestId = assignRequestService.requestAssign(1L, 6L, 2L).getMyRequest().getRequestId();
        mockMvc.perform(post("/api/teams/1/assign-requests/" + requestId + "/reject"))
                .andExpect(status().isNoContent());
    }

    @Test
    void 팀장은_담당_요청을_보낼_수_없다() throws Exception {
        mockMvc.perform(post("/api/teams/1/tasks/6/assign-requests"))
                .andExpect(status().isForbidden());
    }

    // ----- F-6 자기 지정 -----

    @Test
    void 내가_맡기는_바로_담당자가_되고_두_번은_409() throws Exception {
        mockMvc.perform(post("/api/teams/1/tasks/5/self-assign"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myStatus").value("TODO"))
                .andExpect(jsonPath("$.unassigned").value(false));
        mockMvc.perform(post("/api/teams/1/tasks/5/self-assign"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_ASSIGNEE"));
        mockMvc.perform(get("/api/teams/1/home"))
                .andExpect(jsonPath("$.mine[?(@.taskId == 5)]", hasSize(1)));
    }

    // ----- E-6 배정 제안 보내기, E-2 팀장용 상세 -----

    @Test
    void 배정_제안을_여러_명에게_보내고_중복은_409와_대상자를_준다() throws Exception {
        mockMvc.perform(post("/api/teams/1/tasks/6/offers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[2,3,2]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.offers", hasSize(2)))
                .andExpect(jsonPath("$.offers[0].user.userId").value(2));

        mockMvc.perform(post("/api/teams/1/tasks/6/offers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[2]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_PENDING"))
                .andExpect(jsonPath("$.details.userIds[0]").value(2));

        mockMvc.perform(get("/api/teams/1/tasks/6"))
                .andExpect(jsonPath("$.pendingOffers", hasSize(2)))
                .andExpect(jsonPath("$.offerableUsers", hasSize(2)))
                .andExpect(jsonPath("$.linkedPendingCount").value(2))
                .andExpect(jsonPath("$.can.offer").value(true));
    }

    @Test
    void 배정_제안_대상_검증() throws Exception {
        mockMvc.perform(post("/api/teams/1/tasks/6/offers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/teams/1/tasks/6/offers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[1,7]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].code").value("NOT_ALLOWED_TARGET"))
                .andExpect(jsonPath("$.fieldErrors[1].code").value("NOT_A_TEAM_MEMBER"));
        mockMvc.perform(post("/api/teams/1/tasks/1/offers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[2,3]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_ASSIGNEE"))
                .andExpect(jsonPath("$.details.userIds", hasSize(1)));
    }

    // ----- E-4 삭제 -----

    @Test
    void 삭제하면_대기_중인_요청과_제안을_함께_취소하고_이후_409() throws Exception {
        assignRequestService.requestAssign(1L, 6L, 2L);
        mockMvc.perform(post("/api/teams/1/tasks/6/offers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[3]}"))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/teams/1/tasks/6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledCount").value(2));
        mockMvc.perform(get("/api/teams/1/tasks/6"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_DELETED"))
                .andExpect(jsonPath("$.message").value("삭제된 업무입니다."));
        mockMvc.perform(delete("/api/teams/1/tasks/6"))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/teams/1/inbox"))
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    /**
     * 기한이 지났지만 예약 작업(L8·L9) 전이라 PENDING으로 남은 요청·제안 (사용자 결정 2026-12-29, 코드 리뷰 R1).
     * 전에는 같은 사람에게 다시 제안하면 DB 제약에 걸려 500이었고, 업무를 지워도 PENDING으로 남았습니다.
     */
    @Test
    void 기한이_지난_요청과_제안도_대기_중으로_보고_삭제하면_함께_취소한다() throws Exception {
        assignRequestService.requestAssign(1L, 6L, 3L);
        mockMvc.perform(post("/api/teams/1/tasks/6/offers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[2]}"))
                .andExpect(status().isCreated());
        jdbcTemplate.update("UPDATE assign_request SET expires_at = expires_at - INTERVAL 13 HOUR");
        jdbcTemplate.update("UPDATE assign_offer SET expires_at = expires_at - INTERVAL 25 HOUR");

        // 12시간이 지난 요청은 팀장이 처리할 수 없어 요청함에서 빠집니다(F17-1).
        mockMvc.perform(get("/api/teams/1/inbox"))
                .andExpect(jsonPath("$.items", hasSize(0)));

        mockMvc.perform(post("/api/teams/1/tasks/6/offers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userIds\":[2]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_PENDING"))
                .andExpect(jsonPath("$.details.userIds[0]").value(2));

        // 팀 1의 ACTIVE 팀원 1~5 중 나(1)와 제안 대기 중(2)을 뺀 3명
        mockMvc.perform(get("/api/teams/1/tasks/6"))
                .andExpect(jsonPath("$.pendingOffers", hasSize(1)))
                .andExpect(jsonPath("$.offerableUsers", hasSize(3)))
                .andExpect(jsonPath("$.linkedPendingCount").value(2));

        mockMvc.perform(delete("/api/teams/1/tasks/6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledCount").value(2));
        Integer stillPending = jdbcTemplate.queryForObject(
                "SELECT (SELECT COUNT(*) FROM assign_request WHERE status = 'PENDING')"
                        + " + (SELECT COUNT(*) FROM assign_offer WHERE status = 'PENDING')", Integer.class);
        assertThat(stillPending).isZero();
    }

    // ----- E-5 담당자 빼기 -----

    @Test
    void 담당자를_빼서_0명이_되면_담당자_없는_업무로_돌아간다() throws Exception {
        mockMvc.perform(delete("/api/teams/1/tasks/2/assignees/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.unassigned").value(false));
        mockMvc.perform(delete("/api/teams/1/tasks/1/assignees/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskStatus").value("TODO"))
                .andExpect(jsonPath("$.unassigned").value(true));
        mockMvc.perform(delete("/api/teams/1/tasks/1/assignees/2"))
                .andExpect(status().isNotFound());
    }

    // ----- F-7 팀장이 대신 변경 -----

    @Test
    void 팀장이_대신_바꾸면_기록에_원래_담당자가_남는다() throws Exception {
        mockMvc.perform(patch("/api/teams/1/tasks/2/assignees/3/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskStatus").value("IN_PROGRESS"));
        mockMvc.perform(get("/api/teams/1/activity?size=1&category=TASK"))
                .andExpect(jsonPath("$.items[0].actor.userId").value(1))
                .andExpect(jsonPath("$.items[0].onBehalfOf.userId").value(3));

        // 같은 값으로 바꾸면 기록하지 않습니다.
        mockMvc.perform(patch("/api/teams/1/tasks/2/assignees/3/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/teams/1/activity?size=2&category=TASK"))
                .andExpect(jsonPath("$.items[1].eventType").value("TASK_CREATED"));
    }

    // ----- D-6 팀장 화면 -----

    @Test
    void 팀_화면은_팀장에게_팀장_내보내기_현황을_주지_않는다() throws Exception {
        mockMvc.perform(get("/api/teams/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.me.role").value("LEADER"))
                .andExpect(jsonPath("$.leaderKick").doesNotExist())
                .andExpect(jsonPath("$.can.leave").value(false))
                .andExpect(jsonPath("$.leaveBlockedReason").value("LEADER_CANNOT_LEAVE"))
                .andExpect(jsonPath("$.members[0].can.kickRequest").value(false))
                .andExpect(jsonPath("$.members[1].can.kickRequest").value(true));
    }
}
