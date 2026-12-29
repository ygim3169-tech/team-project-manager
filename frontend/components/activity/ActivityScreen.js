"use client";

import { useEffect, useRef, useState } from "react";
import { getActivity } from "@/lib/api";
import { STATUS_PILLS, kstDateHeading, kstTime, userName } from "@/lib/format";
import { TaskLink } from "@/components/common/TaskCells";
import AppHead from "@/components/team/AppHead";
import { useTeam } from "@/components/team/TeamContext";
import TaskDetailPanel from "@/components/task/TaskDetailPanel";

// C7 활동 기록 (ui-spec C7, api-spec D-5).
// 최신이 위, 날짜마다 그룹 머리. 처음 50줄, [더 보기]로 이어서 받습니다(cursor).
// 지금 기록되는 종류는 업무 등록과 담당자별 상태 변경입니다. 팀 운영 기록은 L9~L11에서 더해집니다.

const PAGE_SIZE = 50;

export default function ActivityScreen() {
  const { teamId } = useTeam();
  const [items, setItems] = useState([]);
  const [nextCursor, setNextCursor] = useState(null);
  const [loaded, setLoaded] = useState(false);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState(null);
  const [openTaskId, setOpenTaskId] = useState(null);
  const loadingRef = useRef(false);

  // cursor가 없으면 처음부터 다시 받고, 있으면 이어 붙입니다.
  async function loadPage(cursor) {
    if (loadingRef.current) {
      return;
    }
    loadingRef.current = true;
    setLoading(true);
    setLoadError(null);
    try {
      const data = await getActivity(teamId, cursor, PAGE_SIZE);
      if (cursor) {
        setItems(items.concat(data.items));
      } else {
        setItems(data.items);
      }
      setNextCursor(data.nextCursor);
      setLoaded(true);
    } catch (error) {
      setLoadError(error);
    }
    loadingRef.current = false;
    setLoading(false);
  }

  useEffect(() => {
    loadPage(null);
  }, [teamId]);

  // 날짜 그룹 머리를 끼워 넣습니다.
  const rows = [];
  let lastDate = "";
  for (const item of items) {
    const date = item.createdAt.slice(0, 10);
    if (date !== lastDate) {
      rows.push(<tr className="date-row" key={"d" + date}><td colSpan={4}>{kstDateHeading(item.createdAt)}</td></tr>);
      lastDate = date;
    }
    rows.push(<ActivityRow key={item.logId} item={item} onOpen={setOpenTaskId} />);
  }

  return (
    <>
      <AppHead>
        <div className="toolbar">
          <h1 className="toolbar__title">활동 기록</h1>
          <span className="sub">최신 기록이 위에 옵니다. 기록은 수정하거나 삭제할 수 없습니다.</span>
        </div>
      </AppHead>

      <div className="page">
        {!loaded && !loadError && <p className="sub" role="status">불러오는 중…</p>}
        {loadError && (
          <div className="empty field" role="alert">
            {loadError.message}
            <br />
            <button className="btn" type="button" onClick={() => loadPage(loaded ? nextCursor : null)} disabled={loading}>다시 시도</button>
          </div>
        )}
        {loaded && items.length === 0 && <div className="empty">아직 기록이 없습니다.</div>}
        {items.length > 0 && (
          <div className="gt">
            <table className="table">
              <thead>
                <tr><th style={{ width: "80px" }}>시각</th><th style={{ width: "110px" }}>구분</th><th style={{ width: "150px" }}>사람</th><th>내용</th></tr>
              </thead>
              <tbody>{rows}</tbody>
            </table>
            {nextCursor && (
              <button className="gt-more" type="button" onClick={() => loadPage(nextCursor)} disabled={loading}>
                {loading ? "불러오는 중…" : "더 보기"}
              </button>
            )}
          </div>
        )}
      </div>

      {openTaskId !== null && (
        <TaskDetailPanel taskId={openTaskId} onClose={() => setOpenTaskId(null)} onChanged={() => loadPage(null)} />
      )}
    </>
  );
}

function ActivityRow({ item, onOpen }) {
  const teamCategory = item.category === "TEAM";
  return (
    <tr className={teamCategory ? "is-info" : undefined}>
      <td className="num">{kstTime(item.createdAt)}</td>
      <td>
        {teamCategory
          ? <span className="pill pill--kind pill--info">팀 운영</span>
          : <span className="pill pill--kind pill--todo">업무 진행</span>}
      </td>
      <td>
        {item.actor ? userName(item.actor) : "—"}
        {item.onBehalfOf && <> <span className="sub">대신 변경</span></>}
      </td>
      <td><ActivityContent item={item} onOpen={onOpen} /></td>
    </tr>
  );
}

// 기록 내용 문장. 삭제된 업무는 이름만 보이고 링크가 없습니다(ui-spec C7).
function ActivityContent({ item, onOpen }) {
  let taskName = null;
  if (item.task) {
    taskName = item.task.deleted
      ? <span>{item.task.title}</span>
      : <TaskLink taskId={item.task.taskId} title={item.task.title} onOpen={onOpen} />;
  }

  if (item.eventType === "TASK_CREATED") {
    return <>{taskName} 업무를 등록했습니다.</>;
  }
  if (item.eventType === "STATUS_CHANGED") {
    const pill = item.detail ? STATUS_PILLS[item.detail.to] : null;
    const statusText = pill ? <span className={pill.className}>{pill.label}</span> : null;
    // "할 일로", "진행 중으로", "완료로"
    const particle = item.detail && item.detail.to === "IN_PROGRESS" ? "으로" : "로";
    if (item.onBehalfOf) {
      return <>{userName(item.onBehalfOf)} 님의 {taskName} 상태를 {statusText}{particle} 바꿨습니다.</>;
    }
    return <>{taskName} 상태를 {statusText}{particle} 바꿨습니다.</>;
  }
  return <>{taskName}</>;
}
