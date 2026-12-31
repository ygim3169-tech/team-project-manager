package com.teamplan.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.auth.dto.LastTeamRequest;
import com.teamplan.auth.entity.User;
import com.teamplan.auth.repository.UserRepository;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;

/**
 * MeService.saveLastTeam 단위 테스트 (api-spec B-2, 0-3 공통 오류). Spring·MySQL 없이 Mockito만 씁니다.
 */
@ExtendWith(MockitoExtension.class)
class MeServiceTest {

    private static final Long USER_ID = 2L;
    private static final Long TEAM_ID = 1L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 31, 10, 0, 0);

    @Mock
    private UserRepository userRepository;
    @Mock
    private TeamPermission teamPermission;
    @Mock
    private KstClock kstClock;

    @InjectMocks
    private MeService meService;

    private LastTeamRequest request(Long teamId) {
        LastTeamRequest request = new LastTeamRequest();
        request.setTeamId(teamId);
        return request;
    }

    @Test
    void 성공하면_lastTeamId와_updatedAt이_바뀐다() {
        User user = new User("a@example.com", "hash", "이서준", NOW.minusDays(30));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(kstClock.now()).thenReturn(NOW);

        meService.saveLastTeam(USER_ID, request(TEAM_ID));

        verify(teamPermission).requireActiveMember(TEAM_ID, USER_ID);
        assertThat(user.getLastTeamId()).isEqualTo(TEAM_ID);
        assertThat(user.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void teamId가_null이면_400_VALIDATION_FAILED_teamId_REQUIRED이고_아무것도_조회하지_않는다() {
        ValidationFailedException e = assertThrows(ValidationFailedException.class,
                () -> meService.saveLastTeam(USER_ID, request(null)));

        assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(e.getReason()).isEqualTo("VALIDATION_FAILED");
        assertThat(e.getFieldErrors()).hasSize(1);
        assertThat(e.getFieldErrors().get(0).getField()).isEqualTo("teamId");
        assertThat(e.getFieldErrors().get(0).getCode()).isEqualTo("REQUIRED");
        verifyNoInteractions(teamPermission, userRepository);
    }

    @Test
    void 팀이_없거나_참여한_적_없으면_404이고_User는_바뀌지_않는다() {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "NOT_FOUND"))
                .when(teamPermission).requireActiveMember(TEAM_ID, USER_ID);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> meService.saveLastTeam(USER_ID, request(TEAM_ID)));

        assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(userRepository);
    }

    @Test
    void 삭제된_팀이거나_ACTIVE가_아니면_410이고_User는_바뀌지_않는다() {
        doThrow(new ResponseStatusException(HttpStatus.GONE, "NOT_A_MEMBER"))
                .when(teamPermission).requireActiveMember(TEAM_ID, USER_ID);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> meService.saveLastTeam(USER_ID, request(TEAM_ID)));

        assertThat(e.getStatusCode()).isEqualTo(HttpStatus.GONE);
        assertThat(e.getReason()).isEqualTo("NOT_A_MEMBER");
        verifyNoInteractions(userRepository);
    }
}
