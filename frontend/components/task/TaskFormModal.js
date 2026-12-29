"use client";

import { useEffect, useRef, useState } from "react";
import { ApiError, RETRY_MESSAGE, createTask, updateTask } from "@/lib/api";

// C3 업무 등록·수정 모달 (ui-spec C3, api-spec E-1·E-3).
// 등록할 때 함께 보내는 배정 제안(E-1 offerUserIds)은 서버 쪽이 L5 허락 뒤에 붙으므로 아직 넣지 않습니다.
// today: 서버 기준 오늘(KST, "YYYY-MM-DD"). 마감일 선택기의 최소값입니다.
// task: 수정할 업무(E-2 상세 응답). 없으면 등록 모드입니다.
//   수정 성공 → onSaved(), 다른 사람이 먼저 고침(409 VERSION_CONFLICT) → onConflict(error)
export default function TaskFormModal({ teamId, today, task, onClose, onCreated, onSaved, onConflict }) {
  const editing = Boolean(task);
  const initialTitle = editing ? task.title : "";
  const initialDescription = editing && task.description ? task.description : "";
  const initialDueDate = editing && task.due.dueDate ? task.due.dueDate : "";
  const [title, setTitle] = useState(initialTitle);
  const [description, setDescription] = useState(initialDescription);
  const [dueDate, setDueDate] = useState(initialDueDate);
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [confirmingClose, setConfirmingClose] = useState(false);
  // 같은 요청을 두 번 보내지 않게 막습니다. state는 다음 렌더링까지 바뀌지 않아서 ref로 바로 확인합니다.
  const submittingRef = useRef(false);

  const dirty = title !== initialTitle || description !== initialDescription || dueDate !== initialDueDate;

  // [취소]·바깥 클릭·Esc: 입력한 내용이 있으면 확인 창을 띄웁니다(ui-spec 1-3).
  function requestClose() {
    if (submittingRef.current) {
      return;
    }
    if (dirty) {
      setConfirmingClose(true);
    } else {
      onClose();
    }
  }

  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key === "Escape") {
        requestClose();
      }
    }
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  });

  async function handleSubmit(event) {
    event.preventDefault();
    if (submittingRef.current) {
      return;
    }
    submittingRef.current = true;
    setSubmitting(true);
    setFieldErrors({});
    setFormError("");
    setConfirmingClose(false);

    try {
      if (editing) {
        await updateTask(teamId, task.taskId, {
          title: title,
          description: description === "" ? null : description,
          dueDate: dueDate === "" ? null : dueDate,
          version: task.version,
        });
      } else {
        await createTask(teamId, {
          title: title,
          description: description === "" ? null : description,
          dueDate: dueDate === "" ? null : dueDate,
        });
      }
    } catch (error) {
      if (editing && error instanceof ApiError && error.code === "VERSION_CONFLICT") {
        submittingRef.current = false;
        setSubmitting(false);
        onConflict(error);
        return;
      }
      showError(error);
      submittingRef.current = false;
      setSubmitting(false);
      return;
    }

    submittingRef.current = false;
    setSubmitting(false);
    if (editing) {
      onSaved();
    } else {
      onCreated();
    }
  }

  // 실패 응답을 입력란 아래(400) 또는 모달 위쪽 안내로 보여 줍니다. 입력값은 그대로 둡니다.
  function showError(error) {
    if (!(error instanceof ApiError)) {
      setFormError(RETRY_MESSAGE);
      return;
    }
    const nextFieldErrors = {};
    let shownInField = false;
    for (const fieldError of error.fieldErrors) {
      if (fieldError.field === "title" || fieldError.field === "description" || fieldError.field === "dueDate") {
        if (!nextFieldErrors[fieldError.field]) {
          nextFieldErrors[fieldError.field] = fieldError.message;
        }
        shownInField = true;
      }
    }
    setFieldErrors(nextFieldErrors);
    if (!shownInField) {
      setFormError(error.message);
    }
  }

  return (
    <div className="overlay is-open">
      <div className="overlay__dim" onClick={requestClose} aria-hidden="true"></div>
      <form className="modal" role="dialog" aria-modal="true" aria-labelledby="new-title" onSubmit={handleSubmit} noValidate>
        <h2 className="modal__head" id="new-title">{editing ? "업무 수정" : "업무 등록"}</h2>
        <div className="modal__body">
          {formError && (
            <p className="alert alert--danger field" role="alert">{formError}</p>
          )}
          <label className="field">
            <span className="field__label">제목 (필수)</span>
            <input
              className={fieldErrors.title ? "input input--error" : "input"}
              value={title}
              onChange={(event) => setTitle(event.target.value)}
              aria-invalid={fieldErrors.title ? "true" : "false"}
              autoFocus
            />
            {fieldErrors.title && <span className="field__error">{fieldErrors.title}</span>}
          </label>
          <label className="field">
            <span className="field__label">설명</span>
            <textarea
              className="textarea"
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              aria-invalid={fieldErrors.description ? "true" : "false"}
            ></textarea>
            {fieldErrors.description && <span className="field__error">{fieldErrors.description}</span>}
          </label>
          <label className="field">
            <span className="field__label">마감일 (선택)</span>
            <input
              className={fieldErrors.dueDate ? "input input--error" : "input"}
              type="date"
              min={today}
              value={dueDate}
              onChange={(event) => setDueDate(event.target.value)}
              aria-invalid={fieldErrors.dueDate ? "true" : "false"}
              style={{ width: "180px" }}
            />
            {fieldErrors.dueDate
              ? <span className="field__error">{fieldErrors.dueDate}</span>
              : <span className="field__hint">오늘 이후 날짜만 고를 수 있습니다.</span>}
          </label>
          {!editing && <p className="alert alert--info">담당자가 정해질 때까지 &apos;담당자 없는 업무&apos;에 들어갑니다.</p>}

          {confirmingClose && (
            <div className="confirm" role="alertdialog" aria-labelledby="new-close-title" style={{ marginTop: "var(--space-4)" }}>
              <div className="confirm__body"><p className="confirm__title" id="new-close-title">작성 중인 내용이 사라집니다. 닫을까요?</p></div>
              <div className="confirm__foot">
                <button className="btn" type="button" onClick={() => setConfirmingClose(false)}>계속 작성</button>
                <button className="btn btn--primary" type="button" onClick={onClose}>닫기</button>
              </div>
            </div>
          )}
        </div>
        <div className="modal__foot">
          <button className="btn" type="button" onClick={requestClose} disabled={submitting}>취소</button>
          <button className="btn btn--primary" type="submit" disabled={submitting}>
            {submitting ? "저장 중…" : "저장"}
          </button>
        </div>
      </form>
    </div>
  );
}
