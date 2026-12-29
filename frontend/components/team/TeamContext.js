"use client";

import { createContext, useContext, useEffect, useRef, useState } from "react";
import { getSummary, getTeam } from "@/lib/api";

// C0 팀 공통 틀이 쓰는 값 (architecture 2-2 app/teams/[teamId]/layout.js).
// - summary(D-1): 상단바·탭 배지·배너. 30초마다, 화면이 보일 때만 다시 부릅니다(T6).
// - team(D-6): 팀원 목록. 필터의 이름 목록과 역할 표시에 씁니다.
// - nowMs: 서버 시각 기준 지금. 남은 시간(HH:MM)을 1분마다 다시 계산합니다.
// 화면에서 동작이 성공하면 refreshSummary()를 불러 배지를 바로 바꿉니다(F7-2 "바로 바뀜").

const POLL_MS = 30000;
const TICK_MS = 60000;

const TeamContext = createContext(null);

export function useTeam() {
  return useContext(TeamContext);
}

export function TeamProvider({ teamId, children }) {
  const [summary, setSummary] = useState(null);
  const [summaryError, setSummaryError] = useState(null);
  const [team, setTeam] = useState(null);
  const [nowMs, setNowMs] = useState(0);
  // 서버 시각 - 브라우저 시각. 브라우저 시계가 틀려도 남은 시간은 서버 기준으로 셉니다.
  const offsetRef = useRef(0);

  async function refreshSummary() {
    try {
      const data = await getSummary(teamId);
      offsetRef.current = new Date(data.serverTime).getTime() - Date.now();
      setNowMs(Date.now() + offsetRef.current);
      setSummary(data);
      setSummaryError(null);
    } catch (error) {
      setSummaryError(error);
    }
  }

  async function refreshTeam() {
    try {
      const data = await getTeam(teamId);
      setTeam(data);
    } catch (error) {
      // 팀원 목록을 못 받으면 필터만 비어 보입니다. 화면별 오류는 각 화면이 보여 줍니다.
    }
  }

  useEffect(() => {
    refreshSummary();
    refreshTeam();

    const pollTimer = setInterval(() => {
      if (document.visibilityState === "visible") {
        refreshSummary();
      }
    }, POLL_MS);
    const tickTimer = setInterval(() => {
      setNowMs(Date.now() + offsetRef.current);
    }, TICK_MS);
    function handleVisibility() {
      if (document.visibilityState === "visible") {
        refreshSummary();
      }
    }
    document.addEventListener("visibilitychange", handleVisibility);
    return () => {
      clearInterval(pollTimer);
      clearInterval(tickTimer);
      document.removeEventListener("visibilitychange", handleVisibility);
    };
    // teamId가 바뀔 때만 다시 시작합니다.
  }, [teamId]);

  let isLeader = false;
  if (summary && summary.me.role === "LEADER") {
    isLeader = true;
  }

  const value = {
    teamId: teamId,
    summary: summary,
    summaryError: summaryError,
    team: team,
    isLeader: isLeader,
    nowMs: nowMs,
    refreshSummary: refreshSummary,
    refreshTeam: refreshTeam,
  };
  return <TeamContext.Provider value={value}>{children}</TeamContext.Provider>;
}
