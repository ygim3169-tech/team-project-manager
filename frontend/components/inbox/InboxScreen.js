"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { ApiError, RETRY_MESSAGE, approveAssignRequest, getInbox, rejectAssignRequest } from "@/lib/api";
import { kstMonthDayTime, levelRowClass, remainingTime, userName } from "@/lib/format";
import { TaskLink } from "@/components/common/TaskCells";
import AppHead from "@/components/team/AppHead";
import { useTeam } from "@/components/team/TeamContext";
import TaskDetailPanel from "@/components/task/TaskDetailPanel";

// C4 요청함 (팀장 전용) (ui-spec C4, api-spec F-3~F-5).
// 남은 시간이 적은 순(서버 정렬). 팀 삭제·내보내기 요청 항목은 팀 운영 단계(L9)에서 더합니다.

const REJECT_REASON_MAX = 200;

export default function InboxScreen() {
  const { teamId, nowMs, refreshSummary } = useTeam();
  const [inbox, setInbox] = useState(null);
  const [loadError, setLoadError] = useState(null);
  const [actionMessage, setActionMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const [rejecting, setRejecting] = useState(null);
  const [openTaskId, setOpenTaskId] = useState(null);
  const busyRef = useRef(false);

  async function loadInbox() {
    try {
      const data = await getInbox(teamId);
      setInbox(data);
      setLoadError(null);
    } catch (error) {
      setInbox(null);
      setLoadError(error);
    }
  }

  useEffect(() => {
    loadInbox();
  }, [teamId]);

  // 성공하면 항목이 빠집니다. 이미 처리된 요청 등(E6)은 문구를 보여 주고 목록을 새로 고칩니다.
  // 결과: "done"(성공 또는 E6 등으로 목록을 새로 고침), "invalid"(입력 오류 400, 목록은 그대로), "skipped"(이미 처리 중)
  async function runAction(action, onInvalid) {
    if (busyRef.current) {
      return "skipped";
    }
    busyRef.current = true;
    setBusy(true);
    setActionMessage("");
    let result = "done";
    try {
      await action();
    } catch (error) {
      if (onInvalid && error instanceof ApiError && error.status === 400) {
        onInvalid(error.fieldErrors.length > 0 ? error.fieldErrors[0].message : error.message);
        result = "invalid";
      } else {
        const text = error instanceof ApiError ? error.message : RETRY_MESSAGE;
        setActionMessage(text + " 목록을 새로 고쳤습니다.");
      }
    }
    busyRef.current = false;
    setBusy(false);
    if (result === "done") {
      loadInbox();
      refreshSummary();
    }
    return result;
  }

  function handleApprove(item) {
    runAction(() => approveAssignRequest(teamId, item.requestId));
  }

  let content = null;
  if (loadError && loadError.status === 403) {
    content = (
      <div className="alert alert--danger" role="alert">
        팀장만 이용할 수 있는 화면입니다. <Link className="btn" href={`/teams/${teamId}/home`}>홈으로</Link>
      </div>
    );
  } else if (loadError) {
    content = (
      <div className="empty" role="alert">
        {loadError.message}
        <br />
        <button className="btn" type="button" onClick={loadInbox}>다시 시도</button>
      </div>
    );
  } else if (!inbox) {
    content = <p className="sub" role="status">불러오는 중…</p>;
  } else if (inbox.items.length === 0) {
    content = <div className="empty">처리할 요청이 없습니다.</div>;
  } else {
    content = (
      <div className="gt">
        <table className="table">
          <thead>
            <tr>
              <th style={{ width: "130px" }}>종류</th><th>대상</th><th style={{ width: "110px" }}>요청자</th>
              <th style={{ width: "130px" }}>요청 시각</th><th style={{ width: "110px" }}>남은 시간</th>
              <th style={{ width: "240px", textAlign: "right" }}>동작</th>
            </tr>
          </thead>
          <tbody>
            {inbox.items.map((item) => {
              const remaining = remainingTime(item.deadline, nowMs);
              return (
                <tr key={item.kind + item.requestId} className={levelRowClass(remaining.level)}>
                  <td><span className="pill pill--kind pill--todo">담당 요청</span></td>
                  <td><TaskLink taskId={item.task.taskId} title={item.task.title} onOpen={setOpenTaskId} /></td>
                  <td>{userName(item.requester)}</td>
                  <td className="num">{kstMonthDayTime(item.requestedAt)}</td>
                  <td><span className={remaining.className}>{remaining.text}</span></td>
                  <td className="actions">
                    <button className="btn btn--primary" type="button" disabled={busy} onClick={() => handleApprove(item)}>승인</button>
                    {" "}
                    <button className="btn" type="button" disabled={busy} onClick={() => setRejecting(item)}>거절</button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    );
  }

  return (
    <>
      <AppHead>
        <div className="toolbar">
          <h1 className="toolbar__title">요청함{inbox && inbox.items.length > 0 && ` (${inbox.items.length})`}</h1>
          <span className="sub">담당 요청</span>
          <div className="toolbar__right"><span className="sub">12시간 안에 처리하지 않으면 팀원 투표로 넘어갑니다</span></div>
        </div>
      </AppHead>

      <div className="page">
        {actionMessage && <p className="alert field" role="alert">{actionMessage}</p>}
        {content}
      </div>

      {rejecting && (
        <RejectDialog
          item={rejecting}
          busy={busy}
          onCancel={() => setRejecting(null)}
          onSubmit={async (reason, showFieldError) => {
            const result = await runAction(() => rejectAssignRequest(teamId, rejecting.requestId, reason), showFieldError);
            // 입력 오류(400)면 창을 그대로 두고, 그 밖에는 닫습니다.
            if (result === "done") {
              setRejecting(null);
            }
          }}
        />
      )}

      {openTaskId !== null && (
        <TaskDetailPanel taskId={openTaskId} onClose={() => setOpenTaskId(null)} onChanged={loadInbox} />
      )}
    </>
  );
}

// [거절] → 사유 입력 창(선택, 200자까지) → [거절하기] (ui-spec C4)
function RejectDialog({ item, busy, onCancel, onSubmit }) {
  const [reason, setReason] = useState("");
  const [fieldError, setFieldError] = useState("");

  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key === "Escape" && !busy) {
        onCancel();
      }
    }
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  });

  function handleSubmit(event) {
    event.preventDefault();
    setFieldError("");
    const trimmed = reason.trim();
    onSubmit(trimmed === "" ? null : trimmed, setFieldError);
  }

  return (
    <div className="overlay is-open">
      <div className="overlay__dim" onClick={busy ? undefined : onCancel} aria-hidden="true"></div>
      <form className="modal" role="dialog" aria-modal="true" aria-labelledby="reject-title" onSubmit={handleSubmit} noValidate>
        <h2 className="modal__head" id="reject-title">담당 요청 거절 · {item.task.title} ({userName(item.requester)})</h2>
        <div className="modal__body">
          <label className="field" style={{ margin: 0 }}>
            <span className="field__label">거절 사유 (선택)</span>
            <textarea
              className="textarea"
              placeholder="요청자에게 보여 줍니다"
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              aria-invalid={fieldError ? "true" : "false"}
              autoFocus
            ></textarea>
            {fieldError
              ? <span className="field__error">{fieldError}</span>
              : <span className="field__hint">{REJECT_REASON_MAX}자까지 입력할 수 있습니다.</span>}
          </label>
        </div>
        <div className="modal__foot">
          <button className="btn" type="button" onClick={onCancel} disabled={busy}>취소</button>
          <button className="btn btn--primary" type="submit" disabled={busy}>{busy ? "처리 중…" : "거절하기"}</button>
        </div>
      </form>
    </div>
  );
}
