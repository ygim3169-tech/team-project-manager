// 화면 표시용 변환 모음. 판정(마감 임박, 권한)은 서버가 하고, 화면은 받은 값을 글자로 바꾸기만 합니다(architecture 2-2).

export const STATUS_OPTIONS = [
  { value: "TODO", label: "할 일" },
  { value: "IN_PROGRESS", label: "진행 중" },
  { value: "DONE", label: "완료" },
];

export const STATUS_PILLS = {
  TODO: { label: "할 일", className: "pill pill--todo" },
  IN_PROGRESS: { label: "진행 중", className: "pill pill--progress" },
  DONE: { label: "완료", className: "pill pill--done" },
};

// 탈퇴한 사람은 "(탈퇴한 팀원)"을 덧붙입니다(api-spec 0-7 UserRef).
export function userName(user) {
  if (!user) {
    return "—";
  }
  if (user.left) {
    return user.displayName + " (탈퇴한 팀원)";
  }
  return user.displayName;
}

// 담당자 이름 목록 "이서준, 박하은". 없으면 "—"
export function assigneeNames(assignees) {
  if (!assignees || assignees.length === 0) {
    return "—";
  }
  const names = [];
  for (const assignee of assignees) {
    names.push(userName(assignee.user));
  }
  return names.join(", ");
}

// "YYYY-MM-DD" → "M/D"
export function shortDate(dateText) {
  const parts = dateText.split("-");
  return Number(parts[1]) + "/" + Number(parts[2]);
}

// 서버 시각 문자열("2026-12-22T09:10:00+09:00", KST)을 그대로 잘라 씁니다. 브라우저 시간대와 관계없이 한국 시간으로 보입니다.
export function kstMonthDayTime(dateTimeText) {
  return shortDate(dateTimeText.slice(0, 10)) + " " + dateTimeText.slice(11, 16);
}

export function kstTime(dateTimeText) {
  return dateTimeText.slice(11, 16);
}

export function kstDateHeading(dateTimeText) {
  const parts = dateTimeText.slice(0, 10).split("-");
  return Number(parts[1]) + "월 " + Number(parts[2]) + "일";
}

// 남은 시간 "HH:MM"과 색 (ui-spec 1-2: 3시간 이하 빨강, 6시간 이하 주황, 그 밖 시계 표시)
// nowMs: 서버 시각 기준 지금(밀리초)
export function remainingTime(deadline, nowMs) {
  let minutes = Math.floor((new Date(deadline).getTime() - nowMs) / 60000);
  if (minutes < 0) {
    minutes = 0;
  }
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  const text = String(hours).padStart(2, "0") + ":" + String(rest).padStart(2, "0");
  let level = "PURPLE";
  let className = "due due--time";
  if (minutes <= 180) {
    level = "RED";
    className = "due due--danger";
  } else if (minutes <= 360) {
    level = "ORANGE";
    className = "due due--warn";
  }
  return { text: text, className: className, level: level };
}

// 행 왼쪽 색 띠: 마감 위험 > 주의 (ui-spec 1-2)
export function dueStripeClass(due) {
  if (due.dueLevel === "DANGER" || due.dueLevel === "OVERDUE") {
    return "is-danger";
  }
  if (due.dueLevel === "WARN") {
    return "is-warn";
  }
  return "";
}

export function dueLabelClass(due) {
  if (due.dueLevel === "DANGER" || due.dueLevel === "OVERDUE") {
    return "due due--danger";
  }
  if (due.dueLevel === "WARN") {
    return "due due--warn";
  }
  return "due";
}

// 남은 시간 색 → 배지·배너 색 (RED 빨강, ORANGE 주황, PURPLE 보라)
export function levelBadgeClass(level) {
  if (level === "RED") {
    return "badge badge--danger";
  }
  if (level === "ORANGE") {
    return "badge badge--warn";
  }
  return "badge badge--info";
}

export function levelBannerClass(level) {
  if (level === "RED") {
    return "banner banner--danger";
  }
  if (level === "ORANGE") {
    return "banner banner--warn";
  }
  return "banner banner--info";
}

// 남은 시간 색 → 표의 행 띠
export function levelRowClass(level) {
  if (level === "RED") {
    return "is-danger";
  }
  if (level === "ORANGE") {
    return "is-warn";
  }
  return "";
}
