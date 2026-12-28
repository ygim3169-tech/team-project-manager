package com.teamplan.team.entity;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 팀 참여 (erd B3 team_member). 팀마다 사람당 한 행입니다.
 */
@Getter
@NoArgsConstructor
public class TeamMember {

    private Long id;
    private Long teamId;
    private Long userId;
    private MemberStatus status;
    private LocalDateTime joinedAt;
    private LocalDateTime leftAt;
    private boolean rejoinBlocked;

    /** 팀에 처음 참여할 때 만듭니다. */
    public TeamMember(Long teamId, Long userId, LocalDateTime joinedAt) {
        this.teamId = teamId;
        this.userId = userId;
        this.status = MemberStatus.ACTIVE;
        this.joinedAt = joinedAt;
        this.rejoinBlocked = false;
    }

    /** 저장소가 저장할 때 새 ID를 붙입니다. 다른 곳에서는 부르지 않습니다. */
    public void assignId(Long id) {
        this.id = id;
    }

    /** 자발적으로 팀을 나갑니다(F15-1). 다시 참여할 수 있습니다. */
    public void leave(LocalDateTime leftAt) {
        this.status = MemberStatus.LEFT;
        this.leftAt = leftAt;
        this.rejoinBlocked = false;
    }

    public boolean isActive() {
        return status == MemberStatus.ACTIVE;
    }
}
