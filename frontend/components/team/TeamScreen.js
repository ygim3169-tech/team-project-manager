"use client";

import { useEffect } from "react";
import { userName } from "@/lib/format";
import AppHead from "@/components/team/AppHead";
import { useTeam } from "@/components/team/TeamContext";

// C8 팀 (ui-spec C8, api-spec D-6) — 지금은 ① 팀원 목록만 보여 줍니다.
// 내보내기 요청·팀 삭제·나가기(L9), 팀장 내보내기·교체(L10), 초대(인증 단계 이후)는 해당 단계에서 붙입니다.
export default function TeamScreen() {
  const { team, summary, refreshTeam } = useTeam();

  // 팀 탭에 들어올 때마다 최신 팀원 목록을 받습니다.
  useEffect(() => {
    refreshTeam();
  }, []);

  const myUserId = summary ? summary.me.userId : null;

  return (
    <>
      <AppHead>
        <div className="toolbar">
          <h1 className="toolbar__title">{team ? team.team.name : "팀"}</h1>
          {team && <span className="sub">{team.team.memberCount} / {team.team.capacity}명</span>}
        </div>
      </AppHead>

      <div className="page">
        {!team && <p className="sub" role="status">불러오는 중…</p>}
        {team && (
          <div className="block">
            <div className="block__head">팀원 <span className="count">{team.members.length}</span></div>
            <table className="table">
              <thead><tr><th>이름</th><th>역할</th><th className="num">완료하지 않은 업무</th></tr></thead>
              <tbody>
                {team.members.map((row) => (
                  <tr key={row.user.userId}>
                    <td>{userName(row.user)}{row.user.userId === myUserId && " (나)"}</td>
                    <td>{row.role === "LEADER" ? "팀장" : "팀원"}</td>
                    <td className="num">{row.openTaskCount}건</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </>
  );
}
