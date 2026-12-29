package com.teamplan.view.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.teamplan.auth.entity.User;
import com.teamplan.auth.repository.UserRepository;
import com.teamplan.common.dto.UserRef;
import com.teamplan.common.service.KstClock;
import com.teamplan.common.service.TeamPermission;
import com.teamplan.task.entity.AssignOffer;
import com.teamplan.task.entity.AssignRequest;
import com.teamplan.task.service.AssignOfferService;
import com.teamplan.task.service.AssignRequestService;
import com.teamplan.task.service.TaskService;
import com.teamplan.team.entity.Team;
import com.teamplan.team.entity.TeamMember;
import com.teamplan.team.repository.TeamMemberRepository;
import com.teamplan.view.dto.Banner;
import com.teamplan.view.dto.SummaryBadges;
import com.teamplan.view.dto.SummaryMe;
import com.teamplan.view.dto.SummaryResponse;
import com.teamplan.view.dto.SummaryTeam;

import lombok.RequiredArgsConstructor;

/**
 * 배너·배지 조회 (api-spec D-1, ui-spec C0·1-3).
 * 배너 순서: 배정 제안 → 처리할 요청(팀장) → 투표 → 팀장 교체·팀장 공백.
 * 투표와 팀장 교체는 해당 단계(L8, L10) 전이라 투표 배지는 0, 교체 배너는 없습니다.
 */
@Service
@RequiredArgsConstructor
public class SummaryService {

    /** 남은 시간 색 기준 (ui-spec 1-2, Q12): 3시간 이하 RED, 6시간 이하 ORANGE, 그 밖 PURPLE */
    private static final long RED_MINUTES = 3 * 60;
    private static final long ORANGE_MINUTES = 6 * 60;

    private final TeamPermission teamPermission;
    private final KstClock kstClock;
    private final TaskService taskService;
    private final AssignRequestService assignRequestService;
    private final AssignOfferService assignOfferService;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;

    public SummaryResponse getSummary(Long teamId, Long loginUserId) {
        teamPermission.requireActiveMember(teamId, loginUserId);
        Team team = teamPermission.getTeam(teamId);
        boolean leader = team.isLeader(loginUserId);
        LocalDateTime now = kstClock.now();

        int memberCount = 0;
        for (TeamMember member : teamMemberRepository.findByTeamIdOrderByIdAsc(teamId)) {
            if (member.isActive()) {
                memberCount++;
            }
        }
        SummaryTeam summaryTeam = new SummaryTeam(team.getId(), team.getName(), memberCount, team.getCapacity());
        User me = userRepository.findById(loginUserId).orElse(null);
        String role = "MEMBER";
        if (leader) {
            role = "LEADER";
        }
        SummaryMe summaryMe = new SummaryMe(me.getId(), me.getDisplayName(), role);
        UserRef leaderRef = null;
        if (team.getLeaderUserId() != null) {
            leaderRef = taskService.toUserRef(teamId, team.getLeaderUserId());
        }

        List<Banner> banners = new ArrayList<>();

        // 1. 받은 배정 제안 (빨강, 응답하지 않으면 퇴출)
        List<AssignOffer> offers = assignOfferService.findPendingOffersFor(teamId, loginUserId, now);
        if (!offers.isEmpty()) {
            banners.add(new Banner("OFFER", offers.size(), kstClock.toOffset(offers.get(0).getExpiresAt()), null));
        }

        // 2. 처리할 요청 (팀장)
        Integer inboxCount = null;
        String inboxLevel = null;
        if (leader) {
            List<AssignRequest> requests = assignRequestService.findPendingRequestsInTeam(teamId, now);
            inboxCount = requests.size();
            if (!requests.isEmpty()) {
                LocalDateTime earliest = requests.get(0).getExpiresAt();
                for (AssignRequest request : requests) {
                    if (request.getExpiresAt().isBefore(earliest)) {
                        earliest = request.getExpiresAt();
                    }
                }
                inboxLevel = remainingLevel(now, earliest);
                banners.add(new Banner("INBOX", requests.size(), kstClock.toOffset(earliest), null));
            }
        }

        // 4. 팀장이 없는 동안
        if (team.getLeaderUserId() == null) {
            banners.add(new Banner("NO_LEADER", null, null, null));
        }

        SummaryBadges badges = new SummaryBadges(inboxCount, inboxLevel, 0, null);
        return new SummaryResponse(summaryTeam, summaryMe, leaderRef, badges, banners, kstClock.nowWithOffset());
    }

    private String remainingLevel(LocalDateTime now, LocalDateTime deadline) {
        long minutes = Duration.between(now, deadline).toMinutes();
        if (minutes <= RED_MINUTES) {
            return "RED";
        }
        if (minutes <= ORANGE_MINUTES) {
            return "ORANGE";
        }
        return "PURPLE";
    }
}
