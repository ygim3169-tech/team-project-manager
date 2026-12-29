"use client";

import { useEffect, useState } from "react";
import { getDashboard } from "@/lib/api";
import { assigneeNames, dueLabelClass, dueStripeClass, shortDate, userName } from "@/lib/format";
import { readViewState, writeViewState } from "@/lib/viewState";
import { TaskLink } from "@/components/common/TaskCells";
import AppHead from "@/components/team/AppHead";
import { useTeam } from "@/components/team/TeamContext";
import TaskFormModal from "@/components/task/TaskFormModal";
import TaskDetailPanel from "@/components/task/TaskDetailPanel";

// C5 대시보드 (ui-spec C5, api-spec D-3).
// 집계와 임박·지연 판정은 서버가 하고, 화면은 숫자와 목록을 보여 줍니다.
// 담당자 필터(한 명)는 접속한 동안 유지합니다(F10, T10).

export default function DashboardScreen() {
  const { teamId, team, summary } = useTeam();
  const [member, setMember] = useState("");
  const [viewReady, setViewReady] = useState(false);
  const [dashboard, setDashboard] = useState(null);
  const [loadError, setLoadError] = useState(null);
  const [formOpen, setFormOpen] = useState(false);
  const [openTaskId, setOpenTaskId] = useState(null);

  async function loadDashboard() {
    setLoadError(null);
    try {
      const data = await getDashboard(teamId, member === "" ? null : member);
      setDashboard(data);
    } catch (error) {
      setDashboard(null);
      setLoadError(error);
    }
  }

  useEffect(() => {
    const saved = readViewState(teamId, "dashboard");
    if (saved && saved.member) {
      setMember(String(saved.member));
    }
    setViewReady(true);
  }, [teamId]);

  useEffect(() => {
    if (viewReady) {
      loadDashboard();
    }
  }, [teamId, viewReady, member]);

  function changeMember(value) {
    setMember(value);
    writeViewState(teamId, "dashboard", { member: value });
  }

  function scrollTo(event, id) {
    event.preventDefault();
    const target = document.getElementById(id);
    if (target) {
      target.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  }

  // 역할 표시(팀장)는 팀 화면 응답(D-6)에서 찾습니다.
  const leaderUserId = team && team.leader ? team.leader.userId : null;
  const today = summary ? summary.serverTime.slice(0, 10) : "";
  const filtered = dashboard && dashboard.filterMember !== null;

  return (
    <>
      <AppHead>
        <div className="toolbar">
          <h1 className="toolbar__title">대시보드</h1>
          <select className="select select--auto" aria-label="담당자 필터" value={member} onChange={(event) => changeMember(event.target.value)}>
            <option value="">담당자: 전체</option>
            {team && team.members.map((row) => (
              <option key={row.user.userId} value={row.user.userId}>{userName(row.user)}</option>
            ))}
          </select>
          <div className="toolbar__right">
            <button className="btn btn--primary" type="button" onClick={() => setFormOpen(true)} disabled={!summary}>+ 업무</button>
          </div>
        </div>
      </AppHead>

      <div className="page">
        {!dashboard && !loadError && <p className="sub" role="status">불러오는 중…</p>}
        {loadError && (
          <div className="empty" role="alert">
            {loadError.message}
            <br />
            <button className="btn" type="button" onClick={loadDashboard}>다시 시도</button>
          </div>
        )}

        {dashboard && (
          <>
            <Kpis summary={dashboard.summary} onScroll={scrollTo} />

            <div className="cols-2--even cols-2">
              <div className="block">
                <div className="block__head">팀원별 현황 <span className="block__head-right sub">이름을 누르면 그 사람으로 필터</span></div>
                <table className="table">
                  <thead><tr><th>팀원</th><th className="num">담당</th><th className="num">진행 중</th><th className="num">완료</th></tr></thead>
                  <tbody>
                    {dashboard.members.map((row) => (
                      <tr key={row.user.userId}>
                        <td>
                          <a href="#" onClick={(event) => { event.preventDefault(); changeMember(String(row.user.userId)); }}>{userName(row.user)}</a>
                          {row.user.userId === leaderUserId && <> <span className="sub">팀장</span></>}
                        </td>
                        <td className="num">{row.assignedCount}</td>
                        <td className="num">{row.inProgressCount}</td>
                        <td className="num">{row.doneCount}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="block" id="dash-soon">
                <div className="block__head">마감 임박 <span className="count">{dashboard.dueSoon.length}</span><span className="block__head-right sub">D-1·당일 빨강 · D-2·D-3 주황</span></div>
                <TaskTable tasks={dashboard.dueSoon} emptyText={filtered ? "해당 업무 없음" : "없음"} onOpen={setOpenTaskId} />
              </div>
            </div>

            <div className="block dim" id="dash-late" style={{ marginTop: "16px" }}>
              <div className="block__head">지연 <span className="count">{dashboard.overdue.length}</span></div>
              <TaskTable tasks={dashboard.overdue} emptyText={filtered ? "해당 업무 없음" : "없음"} onOpen={setOpenTaskId} overdue />
            </div>
          </>
        )}
      </div>

      {formOpen && (
        <TaskFormModal teamId={teamId} today={today} onClose={() => setFormOpen(false)} onCreated={() => { setFormOpen(false); loadDashboard(); }} />
      )}
      {openTaskId !== null && (
        <TaskDetailPanel taskId={openTaskId} onClose={() => setOpenTaskId(null)} onChanged={loadDashboard} />
      )}
    </>
  );
}

// 요약 칸 한 줄: 진행률 · 진행 중 · 마감 임박 · 지연 (누르면 그 목록으로 이동)
function Kpis({ summary, onScroll }) {
  let dueSoonClass = "kpi";
  if (summary.dueSoonLevel === "DANGER") {
    dueSoonClass = "kpi kpi--danger";
  } else if (summary.dueSoonLevel === "WARN") {
    dueSoonClass = "kpi kpi--warn";
  }
  return (
    <div className="kpis">
      <div className="kpi kpi--done">
        <p className="kpi__label">진행률 (완료 ÷ 진행 중인 업무)</p>
        {summary.progressRate === null ? (
          <p className="sub" style={{ marginTop: "var(--space-1)" }}>아직 진행 중인 업무가 없습니다. 담당자가 정해진 업무부터 진행률에 포함됩니다.</p>
        ) : (
          <>
            <p className="kpi__value">{summary.doneTaskCount} / {summary.trackedTaskCount} <span style={{ fontSize: "16px" }}>{summary.progressRate}%</span></p>
            <div className="progress"><div className="progress__bar" style={{ width: summary.progressRate + "%" }}></div></div>
          </>
        )}
      </div>
      <div className="kpi kpi--progress">
        <p className="kpi__label">진행 중</p>
        <p className="kpi__value">{summary.inProgressCount}건</p>
      </div>
      <a className={dueSoonClass} href="#dash-soon" onClick={(event) => onScroll(event, "dash-soon")}>
        <p className="kpi__label">마감 임박 (3일 이내){summary.dueSoonLevel === "DANGER" && " · D-1 이내 있음"}</p>
        <p className="kpi__value">{summary.dueSoonCount}건</p>
      </a>
      <a className={summary.overdueCount > 0 ? "kpi kpi--danger" : "kpi"} href="#dash-late" onClick={(event) => onScroll(event, "dash-late")}>
        <p className="kpi__label">지연</p>
        <p className="kpi__value">{summary.overdueCount}건</p>
      </a>
    </div>
  );
}

// 마감 임박·지연 표. 지연은 행을 흐리게 두고 "지연 n일"만 빨강으로 둡니다(ui-spec C5).
function TaskTable({ tasks, emptyText, onOpen, overdue }) {
  if (tasks.length === 0) {
    return <div className="block__body sub">{emptyText}</div>;
  }
  return (
    <table className="table">
      <thead><tr><th>업무명</th><th>담당자</th><th>마감일</th><th>남은 기간</th></tr></thead>
      <tbody>
        {tasks.map((task) => {
          let className = overdue ? "" : dueStripeClass(task.due);
          if (!overdue && task.due.dueLabel === "D-0") {
            className = className + " is-today";
          }
          return (
            <tr key={task.taskId} className={className.trim() === "" ? undefined : className.trim()}>
              <td><TaskLink taskId={task.taskId} title={task.title} onOpen={onOpen} /></td>
              <td>{assigneeNames(task.assignees)}</td>
              <td className="num">{task.due.dueDate ? shortDate(task.due.dueDate) : "—"}</td>
              <td><span className={dueLabelClass(task.due)}>{task.due.dueLabel}</span></td>
            </tr>
          );
        })}
      </tbody>
    </table>
  );
}
