import { STATUS_PILLS, dueLabelClass, shortDate, userName } from "@/lib/format";

// 업무 표의 공통 칸 (ui-spec C1 공통 열). 홈·대시보드·상세가 함께 씁니다.

const MAX_AVATARS = 3;

export function StatusPill({ status }) {
  const pill = STATUS_PILLS[status];
  if (!pill) {
    return <span className="sub">—</span>;
  }
  return <span className={pill.className}>{pill.label}</span>;
}

// 담당자: 이름 첫 글자 원, 3명이 넘으면 "+N"
export function Avatars({ assignees }) {
  if (assignees.length === 0) {
    return <div className="sub">—</div>;
  }
  const names = [];
  for (const assignee of assignees) {
    names.push(userName(assignee.user));
  }
  const shown = assignees.slice(0, MAX_AVATARS);
  return (
    <div className="avatars" title={names.join(", ")}>
      {shown.map((assignee) => (
        <span className="avatar" key={assignee.user.userId}>{assignee.user.displayName.charAt(0)}</span>
      ))}
      {assignees.length > MAX_AVATARS && <span className="avatar">+{assignees.length - MAX_AVATARS}</span>}
    </div>
  );
}

// 마감일 "M/D", 없으면 "—"
export function DueDateCell({ due }) {
  if (!due.dueDate) {
    return <div className="due due--none">—</div>;
  }
  return <div className="num">{shortDate(due.dueDate)}</div>;
}

// 남은 기간: 서버가 준 dueLabel과 dueLevel을 그대로 씁니다.
export function DueLabelCell({ due }) {
  if (!due.dueLabel) {
    return <div className="due due--none">—</div>;
  }
  return <div className={dueLabelClass(due)}>{due.dueLabel}</div>;
}

// 업무 이름 링크. 누르면 C2 상세 패널을 엽니다.
export function TaskLink({ taskId, title, onOpen }) {
  return (
    <a className="task-name" href="#" onClick={(event) => { event.preventDefault(); onOpen(taskId); }}>{title}</a>
  );
}
