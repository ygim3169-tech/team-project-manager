package com.teamplan.team.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.teamplan.team.entity.Team;

/**
 * 팀 임시 저장소 (ArrayList)
 */
@Repository
public class TeamRepository {

    private final List<Team> teams = new ArrayList<>();
    private long nextId = 1;

    /** 새 ID를 붙여 저장하고, 저장한 객체를 돌려줍니다. */
    public synchronized Team save(Team team) {
        team.assignId(nextId);
        nextId++;
        teams.add(team);
        return team;
    }

    /** ID로 찾습니다. 삭제된 팀도 돌려줍니다. 없으면 null입니다. */
    public synchronized Team findById(Long id) {
        for (Team team : teams) {
            if (team.getId().equals(id)) {
                return team;
            }
        }
        return null;
    }
}
