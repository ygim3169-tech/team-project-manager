package com.teamplan.auth.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.teamplan.auth.dto.LastTeamRequest;
import com.teamplan.auth.entity.User;
import com.teamplan.auth.repository.UserRepository;
import com.teamplan.common.dto.ErrorCode;
import com.teamplan.common.dto.FieldErrorDto;
import com.teamplan.common.dto.ValidationFailedException;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * 내 설정 API. 지금은 마지막에 본 팀 저장(B-2)만 있습니다.
 */
@Service
@RequiredArgsConstructor
public class MeService {

    private final UserRepository userRepository;
    private final TeamPermission teamPermission;
    private final KstClock kstClock;

    /**
     * B-2. loginUserId는 Controller가 검증된 토큰의 sub에서 꺼낸 값입니다.
     * teamId가 비어 있으면 400, 팀이 없거나 참여한 적이 없으면 404 NOT_FOUND,
     * 팀이 삭제됐거나 지금 ACTIVE 팀원이 아니면 410 NOT_A_MEMBER (TeamPermission 공통 검사).
     * 검사를 모두 통과한 뒤에만 users.last_team_id를 바꿉니다.
     */
    @Transactional
    public void saveLastTeam(Long loginUserId, LastTeamRequest request) {
        Long teamId = request.getTeamId();
        if (teamId == null) {
            List<FieldErrorDto> errors = new ArrayList<>();
            errors.add(new FieldErrorDto("teamId", "REQUIRED", "팀을 선택해 주세요."));
            throw new ValidationFailedException(errors);
        }

        teamPermission.requireActiveMember(teamId, loginUserId);

        // 지금은 requireActiveMember가 회원 존재를 먼저 검사하므로 이 분기에 오지 않습니다.
        // 그 검사 순서가 바뀌어도 성공 응답의 null 처리로 넘어가지 않도록 남겨 둔 방어용 검사입니다.
        User user = userRepository.findById(loginUserId).orElse(null);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED.name());
        }
        user.changeLastTeam(teamId, kstClock.now());
    }
}
