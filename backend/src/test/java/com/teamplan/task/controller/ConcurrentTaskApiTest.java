package com.teamplan.task.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;

import com.teamplan.support.LoggedInMockMvc;
import com.teamplan.task.service.AssignRequestService;

/**
 * 같은 요청이 거의 동시에 여러 번 들어올 때 (api-spec 0-10, 코드 리뷰 R2, 사용자 결정 2026-12-29).
 * 하나만 성공하고 나머지는 409여야 합니다. 500이 나오거나 둘 이상 성공하면 안 됩니다.
 * 요청은 팀장(김민지, userId 1)이 보냅니다.
 */
@SpringBootTest(properties = "test.login-user-id=1")
@AutoConfigureMockMvc
@Import(LoggedInMockMvc.class)
@ActiveProfiles("test")
@Sql(scripts = "/db/reset-test-data.sql", config = @SqlConfig(encoding = "UTF-8"))
class ConcurrentTaskApiTest {

    private static final int THREADS = 8;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AssignRequestService assignRequestService;

    @Test
    void 같은_version으로_동시에_수정하면_하나만_성공하고_나머지는_409() throws Exception {
        List<RequestBuilder> requests = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            requests.add(patch("/api/teams/1/tasks/2").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"title\":\"동시 수정 " + i + "\",\"version\":0}"));
        }
        List<MvcResult> results = sendAtOnce(requests);

        assertThat(countStatus(results, 200)).isEqualTo(1);
        assertThat(countStatus(results, 409)).isEqualTo(THREADS - 1);
        assertAllConflictsAre(results, "VERSION_CONFLICT");
        // 성공한 한 번만 반영되고 version은 1만 올라갑니다(앞 수정이 덮어써지지 않음).
        Integer version = jdbcTemplate.queryForObject("SELECT version FROM task WHERE id = 2", Integer.class);
        assertThat(version).isEqualTo(1);
    }

    @Test
    void 내가_맡기를_동시에_보내면_한_번만_담당자가_된다() throws Exception {
        List<RequestBuilder> requests = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            requests.add(post("/api/teams/1/tasks/6/self-assign"));
        }
        List<MvcResult> results = sendAtOnce(requests);

        assertThat(countStatus(results, 200)).isEqualTo(1);
        assertThat(countStatus(results, 409)).isEqualTo(THREADS - 1);
        // 늦은 쪽: 이미 담당자(UNIQUE) 또는 동시 변경(DB 잠금 충돌·@Version)
        assertAllConflictsAre(results, "ALREADY_ASSIGNEE", "VERSION_CONFLICT");
        Integer active = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM task_assignment WHERE task_id = 6 AND user_id = 1 AND ended_at IS NULL", Integer.class);
        assertThat(active).isEqualTo(1);
    }

    @Test
    void 같은_요청을_동시에_승인하면_한_번만_처리된다() throws Exception {
        assignRequestService.requestAssign(1L, 6L, 2L);
        List<RequestBuilder> requests = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            requests.add(post("/api/teams/1/assign-requests/1/approve"));
        }
        List<MvcResult> results = sendAtOnce(requests);

        assertThat(countStatus(results, 200)).isEqualTo(1);
        assertThat(countStatus(results, 409)).isEqualTo(THREADS - 1);
        // 늦은 쪽: 이미 처리됨(UNIQUE·@Version) 또는 동시 변경(DB 잠금 충돌)
        assertAllConflictsAre(results, "ALREADY_HANDLED", "VERSION_CONFLICT");
        Integer active = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM task_assignment WHERE task_id = 6 AND user_id = 2 AND ended_at IS NULL", Integer.class);
        assertThat(active).isEqualTo(1);
    }

    /** 요청들을 스레드마다 하나씩, 출발 신호에 맞춰 한꺼번에 보냅니다. */
    private List<MvcResult> sendAtOnce(List<RequestBuilder> requests) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(requests.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MvcResult>> futures = new ArrayList<>();
        for (RequestBuilder request : requests) {
            Callable<MvcResult> task = () -> {
                start.await();
                return mockMvc.perform(request).andReturn();
            };
            futures.add(executor.submit(task));
        }
        start.countDown();
        List<MvcResult> results = new ArrayList<>();
        for (Future<MvcResult> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        executor.shutdown();
        return results;
    }

    private int countStatus(List<MvcResult> results, int status) {
        int count = 0;
        for (MvcResult result : results) {
            if (result.getResponse().getStatus() == status) {
                count++;
            }
        }
        return count;
    }

    /** 409 응답의 code가 모두 허용한 코드 중 하나인지 */
    private void assertAllConflictsAre(List<MvcResult> results, String... codes) throws Exception {
        for (MvcResult result : results) {
            if (result.getResponse().getStatus() == 409) {
                String body = result.getResponse().getContentAsString();
                boolean allowed = false;
                for (String code : codes) {
                    if (body.contains("\"code\":\"" + code + "\"")) {
                        allowed = true;
                    }
                }
                assertThat(allowed).as(body).isTrue();
            }
        }
    }
}
