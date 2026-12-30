"use client";

import { useEffect, useRef, useState } from "react";
import {
  ApiError,
  RETRY_MESSAGE,
  cancelAssignRequest,
  changeAssigneeStatus,
  deleteTask,
  getTask,
  removeAssignee,
  requestAssign,
  selfAssign,
  sendOffers,
} from "@/lib/api";
import { STATUS_OPTIONS, dueLabelClass, remainingTime, shortDate, userName } from "@/lib/format";
import { StatusPill } from "@/components/common/TaskCells";
import { useTeam } from "@/components/team/TeamContext";
import TaskFormModal from "@/components/task/TaskFormModal";

// C2 업무 상세 (오른쪽 패널) (ui-spec C2, api-spec E-2~E-6, F-1·F-2·F-6·F-7).
// 버튼은 서버가 준 can 값대로만 보여 줍니다(Q5: 권한이 없으면 숨김).
// 동작이 성공하면 상세를 다시 불러오고 onChanged()로 원래 화면의 목록도 새로 고칩니다.
// 자동 배정 [거부](F-8)는 팀 운영 단계(L9)에서 붙입니다.
export default function TaskDetailPanel({ taskId, onClose, onChanged }) {
  const { teamId, summary, nowMs, refreshSummary } = useTeam();
  const [detail, setDetail] = useState(null);
  const [loadError, setLoadError] = useState(null);
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const [confirm, setConfirm] = useState(null);
  const [editing, setEditing] = useState(false);
  const [offerUserId, setOfferUserId] = useState("");
  // 같은 동작을 두 번 보내지 않게 막습니다(state는 다음 렌더링까지 바뀌지 않아서 ref로 확인).
  const busyRef = useRef(false);

  const myUserId = summary ? summary.me.userId : null;
  const today = summary ? summary.serverTime.slice(0, 10) : "";

  // keepOnFail: 동작 뒤에 다시 부를 때 true. 실패해도 지금 보이는 상세를 그대로 두고 문구만 보여 줍니다.
  async function loadDetail(keepOnFail) {
    try {
      const data = await getTask(teamId, taskId);
      setDetail(data);
      setLoadError(null);
    } catch (error) {
      if (keepOnFail) {
        setMessage((current) => current || (error instanceof ApiError ? error.message : RETRY_MESSAGE));
        return;
      }
      setDetail(null);
      setLoadError(error);
    }
  }

  useEffect(() => {
    loadDetail();
    // 업무가 바뀔 때만 다시 불러옵니다.
  }, [teamId, taskId]);

  // Esc: 확인 창이 떠 있으면 확인 창만, 아니면 패널을 닫습니다. 수정 모달이 열려 있으면 모달이 처리합니다.
  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key !== "Escape" || editing) {
        return;
      }
      if (confirm) {
        setConfirm(null);
      } else {
        onClose();
      }
    }
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  });

  // 동작 하나를 실행합니다. 실패하면 그 자리에 문구를 보여 주고 최신 상태로 다시 불러옵니다(E2, E6).
  async function runAction(action, closeAfter) {
    if (busyRef.current) {
      return;
    }
    busyRef.current = true;
    setBusy(true);
    setMessage("");
    let failed = false;
    try {
      await action();
    } catch (error) {
      failed = true;
      setMessage(error instanceof ApiError ? error.message : RETRY_MESSAGE);
    }
    busyRef.current = false;
    setBusy(false);
    setConfirm(null);
    onChanged();
    refreshSummary();
    if (closeAfter && !failed) {
      onClose();
      return;
    }
    loadDetail(true);
  }

  function handleSaved() {
    setEditing(false);
    setMessage("");
    loadDetail(true);
    onChanged();
  }

  // 다른 사람이 먼저 고침: 최신 내용을 다시 불러오고 안내합니다.
  function handleConflict(error) {
    setEditing(false);
    setMessage(error.message);
    loadDetail(true);
    onChanged();
  }

  function handleSendOffer() {
    if (offerUserId === "") {
      return;
    }
    const userIds = [Number(offerUserId)];
    runAction(async () => {
      await sendOffers(teamId, taskId, userIds);
      setOfferUserId("");
    }, false);
  }

  const title = detail ? detail.title : "업무 상세";

  return (
    <div className="overlay is-open">
      <div className="overlay__dim" onClick={onClose} aria-hidden="true"></div>
      <aside className="panel" role="dialog" aria-modal="true" aria-labelledby="detail-title">
        <div className="panel__head">
          <h2 className="panel__title" id="detail-title">{title}</h2>
          <button className="btn" type="button" onClick={onClose}>닫기</button>
        </div>

        <div className="panel__body">
          {!detail && !loadError && <p className="sub" role="status">불러오는 중…</p>}
          {loadError && (
            <div className="stack">
              <p className="alert alert--danger" role="alert">{loadError.message}</p>
              {loadError.status === 0 && <button className="btn" type="button" onClick={() => loadDetail(false)}>다시 시도</button>}
            </div>
          )}
          {message && <p className="alert alert--danger field" role="alert">{message}</p>}

          {confirm && detail && (
            <ConfirmBox
              confirm={confirm}
              detail={detail}
              busy={busy}
              onCancel={() => setConfirm(null)}
              onConfirm={() => {
                if (confirm.type === "delete") {
                  runAction(() => deleteTask(teamId, taskId), true);
                } else if (confirm.type === "remove") {
                  runAction(() => removeAssignee(teamId, taskId, confirm.user.userId), false);
                }
              }}
            />
          )}

          {detail && (
            <>
              <dl className="info-rows">
                <dt>마감일</dt>
                <dd>
                  {detail.due.dueDate ? shortDate(detail.due.dueDate) : "—"}
                  {detail.due.dueLabel && <> <span className={dueLabelClass(detail.due)}>{detail.due.dueLabel}</span></>}
                </dd>
                <dt>업무 상태</dt>
                <dd>
                  {detail.unassigned ? <span className="pill pill--todo">담당자 없음</span> : <StatusPill status={detail.status} />}
                  {" "}<span className="sub">담당자별 상태로 자동 계산</span>
                </dd>
                <dt>위치</dt>
                <dd>{detail.unassigned ? "담당자 없는 업무" : "진행 중인 업무"}</dd>
                <dt>등록자</dt>
                <dd>{userName(detail.createdBy)}</dd>
                <dt>설명</dt>
                <dd style={{ whiteSpace: "pre-wrap" }}>{detail.description ? detail.description : <span className="sub">—</span>}</dd>
                {detail.myRequest && (
                  <>
                    <dt>내 요청</dt>
                    <dd><MyRequestView myRequest={detail.myRequest} /></dd>
                  </>
                )}
                {detail.myOffer && (
                  <>
                    <dt>배정 제안</dt>
                    <dd>
                      <span className="pill pill--info">받은 제안</span>{" "}
                      <span className={remainingTime(detail.myOffer.deadline, nowMs).className}>응답 {remainingTime(detail.myOffer.deadline, nowMs).text}</span>
                      {" "}<span className="sub">홈의 &apos;받은 배정 제안&apos;에서 응답합니다</span>
                    </dd>
                  </>
                )}
              </dl>

              <div className="panel__section">
                <p className="panel__section-title">담당자별 상태</p>
                {detail.assignees.length === 0 && <p className="sub">아직 담당자가 없습니다.</p>}
                {detail.assignees.length > 0 && (
                  <table className="table">
                    <tbody>
                      {detail.assignees.map((assignee) => (
                        <tr key={assignee.user.userId}>
                          <td>
                            {userName(assignee.user)}{assignee.user.userId === myUserId && " (나)"}
                            {assignee.autoAssigned && <span className="task-sub"><span className="pill pill--info">자동 배정됨</span></span>}
                          </td>
                          <td>
                            {assignee.can.changeStatus ? (
                              <select
                                className="select select--auto"
                                aria-label={assignee.user.userId === myUserId ? "내 상태" : userName(assignee.user) + " 상태"}
                                value={assignee.status}
                                disabled={busy}
                                onChange={(event) => {
                                  const status = event.target.value;
                                  runAction(() => changeAssigneeStatus(teamId, taskId, assignee.user.userId, status), false);
                                }}
                              >
                                {STATUS_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
                              </select>
                            ) : (
                              <StatusPill status={assignee.status} />
                            )}
                          </td>
                          <td className="actions">
                            {assignee.can.remove && (
                              <button className="btn" type="button" disabled={busy} onClick={() => setConfirm({ type: "remove", user: assignee.user })}>빼기</button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </div>

              {detail.can.offer && (
                <div className="panel__section">
                  <p className="panel__section-title">배정 제안</p>
                  {detail.pendingOffers && detail.pendingOffers.length > 0 && (
                    <ul className="stack sub" style={{ marginBottom: "var(--space-3)" }}>
                      {detail.pendingOffers.map((offer) => (
                        <li key={offer.offerId}>
                          {userName(offer.user)} · 응답 대기 <span className={remainingTime(offer.deadline, nowMs).className}>{remainingTime(offer.deadline, nowMs).text}</span>
                        </li>
                      ))}
                    </ul>
                  )}
                  <div className="row">
                    <select className="select select--auto" aria-label="배정 제안 보낼 팀원" value={offerUserId} onChange={(event) => setOfferUserId(event.target.value)} disabled={busy}>
                      <option value="">팀원 선택</option>
                      {detail.offerableUsers.map((user) => <option key={user.userId} value={user.userId}>{userName(user)}</option>)}
                      {detail.assignees.map((assignee) => (
                        <option key={"a" + assignee.user.userId} value="" disabled>{userName(assignee.user)} (담당자)</option>
                      ))}
                      {detail.pendingOffers && detail.pendingOffers.map((offer) => (
                        <option key={"o" + offer.offerId} value="" disabled>{userName(offer.user)} (제안 대기 중)</option>
                      ))}
                    </select>
                    <button className="btn" type="button" onClick={handleSendOffer} disabled={busy || offerUserId === ""}>배정 제안</button>
                  </div>
                  <p className="field__hint">받은 팀원이 수락해야 담당자가 됩니다. 24시간 동안 응답하지 않으면 팀에서 자동으로 퇴출됩니다.</p>
                </div>
              )}
            </>
          )}
        </div>

        {detail && (
          <div className="panel__foot">
            {detail.can.edit && <button className="btn" type="button" disabled={busy} onClick={() => setEditing(true)}>수정</button>}
            {detail.can.request && (
              <button className="btn btn--primary" type="button" disabled={busy} onClick={() => runAction(() => requestAssign(teamId, taskId), false)}>담당 요청</button>
            )}
            {detail.can.cancelRequest && detail.myRequest && (
              <button className="btn" type="button" disabled={busy} onClick={() => runAction(() => cancelAssignRequest(teamId, detail.myRequest.requestId), false)}>요청 취소</button>
            )}
            {detail.can.selfAssign && (
              <button className="btn btn--primary" type="button" disabled={busy} onClick={() => runAction(() => selfAssign(teamId, taskId), false)}>내가 맡기</button>
            )}
            {detail.can.delete && (
              <button className="btn btn--danger" type="button" disabled={busy} onClick={() => setConfirm({ type: "delete" })}>삭제</button>
            )}
          </div>
        )}
      </aside>

      {editing && detail && (
        <TaskFormModal
          teamId={teamId}
          today={today}
          task={detail}
          onClose={() => setEditing(false)}
          onSaved={handleSaved}
          onConflict={handleConflict}
        />
      )}
    </div>
  );
}

function MyRequestView({ myRequest }) {
  if (myRequest.status === "PENDING") {
    return <span className="pill pill--info">요청 중</span>;
  }
  if (myRequest.status === "ESCALATED") {
    return <span className="pill pill--info">투표 중</span>;
  }
  if (myRequest.status === "REJECTED") {
    return (
      <>
        <span className="pill pill--rejected">거절됨</span>
        {myRequest.rejectReason && <> &quot;{myRequest.rejectReason}&quot;</>}
      </>
    );
  }
  return null;
}

// 되돌리기 어려운 동작의 확인 창 (ui-spec 1-3 영향 미리 보기)
function ConfirmBox({ confirm, detail, busy, onCancel, onConfirm }) {
  let titleText = "";
  let impact = "";
  let confirmLabel = "";
  if (confirm.type === "delete") {
    titleText = "이 업무를 삭제할까요?";
    impact = "이 업무에 걸린 담당 요청·배정 제안 " + detail.linkedPendingCount + "건이 함께 취소됩니다.";
    confirmLabel = "삭제";
  } else {
    titleText = userName(confirm.user) + " 님을 담당자에서 뺄까요?";
    if (detail.assignees.length === 1) {
      impact = "담당자가 0명이 되면 '담당자 없는 업무'로 돌아갑니다.";
    }
    confirmLabel = "빼기";
  }
  return (
    <div className="confirm field" role="alertdialog" aria-labelledby="detail-confirm-title">
      <div className="confirm__body">
        <p className="confirm__title" id="detail-confirm-title">{titleText}</p>
        {impact && <p className="confirm__impact">{impact}</p>}
      </div>
      <div className="confirm__foot">
        <button className="btn" type="button" onClick={onCancel} disabled={busy}>취소</button>
        <button className="btn btn--danger" type="button" onClick={onConfirm} disabled={busy}>{confirmLabel}</button>
      </div>
    </div>
  );
}
