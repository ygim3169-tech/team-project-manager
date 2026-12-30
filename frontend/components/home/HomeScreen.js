"use client";

import { useEffect, useRef, useState } from "react";
import {
  ApiError,
  RETRY_MESSAGE,
  acceptOffer,
  cancelAssignRequest,
  changeAssigneeStatus,
  getHome,
  rejectOffer,
  requestAssign,
  selfAssign,
} from "@/lib/api";
import { STATUS_OPTIONS, dueStripeClass, remainingTime, userName } from "@/lib/format";
import { readViewState, writeViewState } from "@/lib/viewState";
import { Avatars, DueDateCell, DueLabelCell, StatusPill, TaskLink } from "@/components/common/TaskCells";
import AppHead from "@/components/team/AppHead";
import { useTeam } from "@/components/team/TeamContext";
import TaskFormModal from "@/components/task/TaskFormModal";
import TaskDetailPanel from "@/components/task/TaskDetailPanel";

// C1 홈 (ui-spec C1, api-spec D-2).
// 화면은 서버가 준 값(dueLevel, dueLabel, status, myRequest, can)을 보여 주기만 합니다(architecture 2-2).
// 행 버튼: ① 수락·거절(E-7·E-8), ② 내 상태(F-7), ③ 담당 요청·요청 취소·내가 맡기(F-1·F-2·F-6).
// ② 자동 배정 [거부](F-8)는 팀 운영 단계(L9)에서 붙입니다.

const OTHERS_PAGE_SIZE = 10; // ④ 다른 사람 업무는 처음 10줄 (ui-spec 1-3)
const DEFAULT_VIEW = { others: [], closed: { mine: false, unassigned: false, others: false } };

export default function HomeScreen() {
  const { teamId, team, summary, isLeader, nowMs, refreshSummary } = useTeam();
  const [home, setHome] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);
  const [actionMessage, setActionMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const [formOpen, setFormOpen] = useState(false);
  const [openTaskId, setOpenTaskId] = useState(null);
  const [othersShown, setOthersShown] = useState(OTHERS_PAGE_SIZE);
  // 필터와 그룹 접힘은 접속한 동안 유지합니다(F10, T10). 브라우저에서 읽은 뒤(viewReady) 목록을 부릅니다.
  const [view, setView] = useState(DEFAULT_VIEW);
  const [viewReady, setViewReady] = useState(false);
  const busyRef = useRef(false);

  const myUserId = summary ? summary.me.userId : null;

  // 요청이 겹치면(필터를 바꾸는 중에 이전 요청이 늦게 도착) 마지막 요청의 응답만 씁니다.
  const loadSeqRef = useRef(0);
  // 동작(상태 변경 등)이 끝난 뒤 다시 불러올 때도 그 사이에 바꾼 최신 필터를 쓰도록 ref에 둡니다.
  const othersRef = useRef(DEFAULT_VIEW.others);

  // keepOnFail: 동작(상태 변경 등) 뒤에 다시 부를 때 true. 실패해도 지금 보이는 목록을 그대로 두고 문구만 보여 줍니다.
  async function loadHome(keepOnFail) {
    loadSeqRef.current = loadSeqRef.current + 1;
    const seq = loadSeqRef.current;
    setLoading(true);
    if (!keepOnFail) {
      setLoadError(null);
    }
    let data = null;
    let failure = null;
    try {
      data = await getHome(teamId, othersRef.current);
    } catch (error) {
      failure = error;
    }
    if (seq !== loadSeqRef.current) {
      return;
    }
    if (failure && keepOnFail) {
      setActionMessage((current) => current || failure.message);
    } else if (failure) {
      setHome(null);
      setLoadError(failure);
    } else {
      setHome(data);
      setLoadError(null);
    }
    setLoading(false);
  }

  useEffect(() => {
    const saved = readViewState(teamId, "home");
    if (saved) {
      othersRef.current = saved.others || [];
      setView({ others: othersRef.current, closed: { ...DEFAULT_VIEW.closed, ...saved.closed } });
    }
    setViewReady(true);
  }, [teamId]);

  useEffect(() => {
    if (viewReady) {
      loadHome();
    }
    // 화면에 들어올 때와 필터가 바뀔 때 불러옵니다.
  }, [teamId, viewReady, view.others.join(",")]);

  function changeView(nextView) {
    othersRef.current = nextView.others;
    setView(nextView);
    writeViewState(teamId, "home", nextView);
  }

  function toggleOthersFilter(userId) {
    const next = [];
    let removed = false;
    for (const id of view.others) {
      if (id === userId) {
        removed = true;
      } else {
        next.push(id);
      }
    }
    if (!removed) {
      next.push(userId);
    }
    setOthersShown(OTHERS_PAGE_SIZE);
    changeView({ others: next, closed: view.closed });
  }

  function clearOthersFilter() {
    changeView({ others: [], closed: view.closed });
  }

  function handleGroupToggle(group, event) {
    const closed = !event.currentTarget.open;
    if (view.closed[group] === closed) {
      return;
    }
    changeView({ others: view.others, closed: { ...view.closed, [group]: closed } });
  }

  // 행 버튼 하나를 실행합니다. 실패하면 표 위에 문구를 보여 주고, 성공·실패 모두 최신 목록을 다시 받습니다(E6).
  // 다시 받기도 실패하면(서버 중단 등) 지금 목록과 선택 상자 값을 그대로 둡니다.
  async function runAction(action) {
    if (busyRef.current) {
      return;
    }
    busyRef.current = true;
    setBusy(true);
    setActionMessage("");
    try {
      await action();
    } catch (error) {
      setActionMessage(error instanceof ApiError ? error.message : RETRY_MESSAGE);
    }
    busyRef.current = false;
    setBusy(false);
    loadHome(true);
    refreshSummary();
  }

  // 등록 성공(201) → 모달을 닫고 목록을 서버에서 다시 받습니다.
  function handleCreated() {
    setFormOpen(false);
    loadHome(true);
  }

  function handleDetailChanged() {
    loadHome(true);
  }

  // 마감일 선택기의 최소값: 서버 시각(KST, "+09:00")의 날짜 부분
  const today = home ? home.serverTime.slice(0, 10) : "";

  // 필터에 고를 수 있는 사람: 나를 뺀 지금 팀원 (팀원 이름만, '담당자 없음' 없음)
  const filterCandidates = [];
  if (team) {
    for (const member of team.members) {
      if (member.user.userId !== myUserId) {
        filterCandidates.push(member.user);
      }
    }
  }
  let filterLabel = "담당자: 전체";
  if (view.others.length > 0) {
    filterLabel = "담당자: " + view.others.length + "명";
  }

  const actions = {
    busy: busy,
    onOpen: setOpenTaskId,
    accept: (offer) => runAction(() => acceptOffer(teamId, offer.offerId)),
    reject: (offer) => runAction(() => rejectOffer(teamId, offer.offerId)),
    changeMyStatus: (task, status) => runAction(() => changeAssigneeStatus(teamId, task.taskId, myUserId, status)),
    request: (task) => runAction(() => requestAssign(teamId, task.taskId)),
    cancelRequest: (task) => runAction(() => cancelAssignRequest(teamId, task.myRequest.requestId)),
    selfAssign: (task) => runAction(() => selfAssign(teamId, task.taskId)),
  };

  return (
    <>
      <AppHead>
        <div className="toolbar">
          <h1 className="toolbar__title">홈</h1>
          <details className="dropdown">
            <summary className="btn">{filterLabel} ▾</summary>
            <div className="dropdown__menu">
              {filterCandidates.map((user) => (
                <label className="check" key={user.userId}>
                  <input type="checkbox" checked={view.others.includes(user.userId)} onChange={() => toggleOthersFilter(user.userId)} />
                  {" "}{userName(user)}
                </label>
              ))}
            </div>
          </details>
          <span className="sub">&apos;다른 사람 업무&apos;에만 적용</span>
          <div className="toolbar__right">
            <button className="btn btn--primary" type="button" onClick={() => setFormOpen(true)} disabled={!home}>+ 업무</button>
          </div>
        </div>
      </AppHead>

      <div className="page">
        {loading && !home && <p className="sub" role="status">불러오는 중…</p>}

        {loadError && (
          <div className="empty" role="alert">
            {loadError.message}
            <br />
            <button className="btn" type="button" onClick={() => loadHome(false)} disabled={loading}>다시 시도</button>
          </div>
        )}

        {actionMessage && <p className="alert alert--danger field" role="alert">{actionMessage}</p>}

        {home && home.empty && (
          <div className="empty">
            아직 업무가 없습니다. 첫 업무를 등록해 보세요.
            <br />
            <button className="btn btn--primary" type="button" onClick={() => setFormOpen(true)}>+ 업무</button>
          </div>
        )}

        {home && !home.empty && (
          <div className="gt">
            <div className="gt-head">
              <span>업무명</span><span>담당자</span><span>상태</span><span>마감일</span><span>남은 기간</span><span style={{ textAlign: "right" }}>동작</span>
            </div>

            {home.offers.length > 0 && (
              <details className="gt-group gt-group--fixed" id="home-offers" open>
                <summary>받은 배정 제안 <span className="count">{home.offers.length}</span><span className="gt-group__note">응답하지 않으면 퇴출</span></summary>
                {home.offers.map((offer) => (
                  <OfferRowView key={offer.offerId} offer={offer} nowMs={nowMs} actions={actions} />
                ))}
              </details>
            )}

            <details className="gt-group" open={!view.closed.mine} onToggle={(event) => handleGroupToggle("mine", event)}>
              <summary>내 업무 <span className="count">{home.mine.length}</span></summary>
              {home.mine.length === 0 && (
                <div className="empty">
                  {isLeader
                    ? "업무를 등록하거나 배정 제안을 보내 보세요."
                    : <>맡은 업무가 없습니다.<br />아래 &apos;담당자 없는 업무&apos;에서 담당을 요청해 보세요.</>}
                </div>
              )}
              {home.mine.map((task) => (
                <MyTaskRowView key={task.taskId} task={task} actions={actions} />
              ))}
            </details>

            <details className="gt-group" open={!view.closed.unassigned} onToggle={(event) => handleGroupToggle("unassigned", event)}>
              <summary>담당자 없는 업무 <span className="count">{home.unassigned.length}</span></summary>
              {home.unassigned.length === 0 && (
                <div className="empty">
                  담당자를 기다리는 업무가 없습니다.
                  <br />
                  <button className="btn" type="button" onClick={() => setFormOpen(true)}>+ 업무</button>
                </div>
              )}
              {home.unassigned.map((task) => (
                <UnassignedRowView key={task.taskId} task={task} actions={actions} />
              ))}
              <a className="gt-add" href="#" role="button" onClick={(event) => { event.preventDefault(); setFormOpen(true); }}>+ 업무 추가</a>
            </details>

            <details className="gt-group gt-group--dim" open={!view.closed.others} onToggle={(event) => handleGroupToggle("others", event)}>
              <summary>
                다른 사람 업무 <span className="count">{home.others.totalCount}</span>
                {home.others.filtered && <span className="gt-group__note">필터 적용 중 · {filterSummary(home.others.filterUsers)}</span>}
              </summary>
              {home.others.items.length === 0 && !home.others.filtered && (
                <div className="empty">다른 팀원의 업무가 없습니다.</div>
              )}
              {home.others.items.length === 0 && home.others.filtered && (
                <div className="empty">
                  해당 업무 없음
                  <br />
                  <button className="btn" type="button" onClick={clearOthersFilter}>필터 초기화</button>
                </div>
              )}
              {home.others.items.slice(0, othersShown).map((task) => (
                <OtherTaskRowView key={task.taskId} task={task} actions={actions} />
              ))}
              {home.others.items.length > othersShown && (
                <button className="gt-more" type="button" onClick={() => setOthersShown(othersShown + OTHERS_PAGE_SIZE)}>
                  더 보기 ({home.others.items.length - othersShown})
                </button>
              )}
            </details>
          </div>
        )}
      </div>

      {formOpen && (
        <TaskFormModal teamId={teamId} today={today} onClose={() => setFormOpen(false)} onCreated={handleCreated} />
      )}
      {openTaskId !== null && (
        <TaskDetailPanel taskId={openTaskId} onClose={() => setOpenTaskId(null)} onChanged={handleDetailChanged} />
      )}
    </>
  );
}

// "김민지 외 1명"
function filterSummary(users) {
  if (users.length === 0) {
    return "";
  }
  if (users.length === 1) {
    return userName(users[0]);
  }
  return userName(users[0]) + " 외 " + (users.length - 1) + "명";
}

// ① 받은 배정 제안 한 줄
function OfferRowView({ offer, nowMs, actions }) {
  const remaining = remainingTime(offer.deadline, nowMs);
  return (
    <div className="gt-row is-danger">
      <div>
        <TaskLink taskId={offer.task.taskId} title={offer.task.title} onOpen={actions.onOpen} />
        <span className="task-sub">제안: {userName(offer.offeredBy)}(팀장)</span>
      </div>
      <div className="sub">—</div>
      <div><span className="pill pill--info">제안</span></div>
      <DueDateCell due={offer.task.due} />
      <div className={remaining.className}>응답 {remaining.text}</div>
      <div className="gt-cell-actions">
        <button className="btn btn--primary" type="button" disabled={actions.busy} onClick={() => actions.accept(offer)}>수락</button>
        <button className="btn" type="button" disabled={actions.busy} onClick={() => actions.reject(offer)}>거절</button>
      </div>
    </div>
  );
}

// ② 내 업무 한 줄. 동작 열의 선택 상자가 내 상태입니다.
function MyTaskRowView({ task, actions }) {
  let stripe = dueStripeClass(task.due);
  if (stripe === "" && task.autoAssigned) {
    stripe = "is-info";
  }
  return (
    <div className={rowClass(stripe, task.due)}>
      <div>
        <TaskLink taskId={task.taskId} title={task.title} onOpen={actions.onOpen} />
        {task.autoAssigned && <span className="task-sub"><span className="pill pill--info">자동 배정됨</span></span>}
        {!task.autoAssigned && task.assignees.length > 1 && <span className="task-sub">공동 담당</span>}
      </div>
      <Avatars assignees={task.assignees} />
      <div><StatusPill status={task.status} /></div>
      <DueDateCell due={task.due} />
      <DueLabelCell due={task.due} />
      <div className="gt-cell-actions">
        <select
          className="select select--auto"
          aria-label={task.title + " 내 상태"}
          value={task.myStatus}
          disabled={actions.busy}
          onChange={(event) => actions.changeMyStatus(task, event.target.value)}
        >
          {STATUS_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
        </select>
      </div>
    </div>
  );
}

// ③ 담당자 없는 업무 한 줄
function UnassignedRowView({ task, actions }) {
  const request = task.myRequest;
  let stripe = dueStripeClass(task.due);
  if (stripe === "" && request && (request.status === "PENDING" || request.status === "ESCALATED")) {
    stripe = "is-info";
  }

  let statusPill = <span className="pill pill--todo">담당자 없음</span>;
  if (request && request.status === "PENDING") {
    statusPill = <span className="pill pill--info">요청 중</span>;
  } else if (request && request.status === "ESCALATED") {
    statusPill = <span className="pill pill--info">투표 중</span>;
  }

  return (
    <div className={rowClass(stripe, task.due)}>
      <div>
        <TaskLink taskId={task.taskId} title={task.title} onOpen={actions.onOpen} />
        <span className="task-sub">
          등록: {userName(task.createdBy)}
          {request && request.status === "REJECTED" && (
            <>
              {" · "}<span className="pill pill--rejected">거절됨</span>
              {request.rejectReason && <> &quot;{request.rejectReason}&quot;</>}
            </>
          )}
        </span>
      </div>
      <div className="sub">—</div>
      <div>{statusPill}</div>
      <DueDateCell due={task.due} />
      <DueLabelCell due={task.due} />
      <div className="gt-cell-actions">
        {task.can.request && (
          <button className="btn btn--primary" type="button" disabled={actions.busy} onClick={() => actions.request(task)}>담당 요청</button>
        )}
        {task.can.cancelRequest && request && (
          <button className="btn" type="button" disabled={actions.busy} onClick={() => actions.cancelRequest(task)}>요청 취소</button>
        )}
        {task.can.selfAssign && (
          <button className="btn btn--primary" type="button" disabled={actions.busy} onClick={() => actions.selfAssign(task)}>내가 맡기</button>
        )}
      </div>
    </div>
  );
}

// ④ 다른 사람 업무 한 줄 (흐리게, 완료는 취소선). 동작 열은 비워 둡니다.
function OtherTaskRowView({ task, actions }) {
  let className = rowClass(dueStripeClass(task.due), task.due);
  if (task.status === "DONE") {
    className = className + " is-done";
  }
  return (
    <div className={className}>
      <div><TaskLink taskId={task.taskId} title={task.title} onOpen={actions.onOpen} /></div>
      <Avatars assignees={task.assignees} />
      <div><StatusPill status={task.status} /></div>
      <DueDateCell due={task.due} />
      <DueLabelCell due={task.due} />
      <div></div>
    </div>
  );
}

// 마감 당일(D-0) 행은 옅은 바탕으로 표시합니다(프로토타입 is-today).
function rowClass(stripe, due) {
  let className = "gt-row";
  if (stripe !== "") {
    className = className + " " + stripe;
  }
  if (due.dueLabel === "D-0") {
    className = className + " is-today";
  }
  return className;
}
