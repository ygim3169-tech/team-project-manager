// 백엔드 API 요청 묶음 (architecture 2-2, 8-2).
// 주소는 .env.local의 NEXT_PUBLIC_API_BASE_URL입니다. 빌드할 때 값이 코드에 들어가므로 이 이름 그대로 읽어야 합니다.
const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL;

// 서버·네트워크 오류일 때 보여 줄 문구 (ui-spec 6장 E7)
export const RETRY_MESSAGE = "잠시 후 다시 시도해 주세요.";

// 실패한 요청. 서버의 오류 응답(api-spec 0-4)을 그대로 담습니다.
// status가 0이면 서버에 닿지 못한 경우(네트워크 오류)입니다.
export class ApiError extends Error {
  constructor(status, code, message, fieldErrors) {
    super(message);
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

async function request(path, options) {
  if (!API_BASE_URL) {
    throw new ApiError(0, "CONFIG_MISSING", "NEXT_PUBLIC_API_BASE_URL이 설정되지 않았습니다. frontend/.env.local을 확인해 주세요.", []);
  }

  let response;
  try {
    response = await fetch(API_BASE_URL + path, options);
  } catch (networkError) {
    throw new ApiError(0, "NETWORK_ERROR", RETRY_MESSAGE, []);
  }

  let body = null;
  try {
    body = await response.json();
  } catch (parseError) {
    body = null;
  }

  // 204 No Content: 성공했고 본문이 없습니다(요청 취소, 거절 등).
  if (response.status === 204) {
    return null;
  }

  if (!response.ok) {
    if (body && body.code) {
      throw new ApiError(response.status, body.code, body.message || RETRY_MESSAGE, body.fieldErrors || []);
    }
    throw new ApiError(response.status, "INTERNAL_ERROR", RETRY_MESSAGE, []);
  }
  if (body === null) {
    throw new ApiError(response.status, "INTERNAL_ERROR", RETRY_MESSAGE, []);
  }
  return body;
}

// D-2 홈 `GET /api/teams/{teamId}/home`. others: ④ 다른 사람 업무 필터로 고른 userId 목록(없으면 전체)
export function getHome(teamId, others) {
  let query = "";
  if (others && others.length > 0) {
    query = "?others=" + others.join(",");
  }
  return request(`/api/teams/${teamId}/home${query}`, { method: "GET" });
}

// E-1 업무 등록 `POST /api/teams/{teamId}/tasks`
export function createTask(teamId, task) {
  return request(`/api/teams/${teamId}/tasks`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(task),
  });
}

function sendJson(method, path, body) {
  const options = { method: method };
  if (body !== undefined) {
    options.headers = { "Content-Type": "application/json" };
    options.body = JSON.stringify(body);
  }
  return request(path, options);
}

// ----- 업무 상세·수정·삭제 (L2) -----

// E-2 업무 상세
export function getTask(teamId, taskId) {
  return request(`/api/teams/${teamId}/tasks/${taskId}`, { method: "GET" });
}

// E-3 업무 수정. changes: { title, description, dueDate, version }
export function updateTask(teamId, taskId, changes) {
  return sendJson("PATCH", `/api/teams/${teamId}/tasks/${taskId}`, changes);
}

// E-4 업무 삭제 → { cancelledCount }
export function deleteTask(teamId, taskId) {
  return request(`/api/teams/${teamId}/tasks/${taskId}`, { method: "DELETE" });
}

// E-5 담당자 빼기 (팀장)
export function removeAssignee(teamId, taskId, userId) {
  return request(`/api/teams/${teamId}/tasks/${taskId}/assignees/${userId}`, { method: "DELETE" });
}

// ----- 담당 요청 (L3) -----

// F-1 담당 요청
export function requestAssign(teamId, taskId) {
  return sendJson("POST", `/api/teams/${teamId}/tasks/${taskId}/assign-requests`);
}

// F-2 담당 요청 취소 (204)
export function cancelAssignRequest(teamId, requestId) {
  return request(`/api/teams/${teamId}/assign-requests/${requestId}`, { method: "DELETE" });
}

// F-3 요청함 (팀장)
export function getInbox(teamId) {
  return request(`/api/teams/${teamId}/inbox`, { method: "GET" });
}

// F-4 담당 요청 승인 (팀장)
export function approveAssignRequest(teamId, requestId) {
  return sendJson("POST", `/api/teams/${teamId}/assign-requests/${requestId}/approve`);
}

// F-5 담당 요청 거절 (팀장, 204). rejectReason은 비워도 됩니다.
export function rejectAssignRequest(teamId, requestId, rejectReason) {
  return sendJson("POST", `/api/teams/${teamId}/assign-requests/${requestId}/reject`, { rejectReason: rejectReason });
}

// F-6 팀장의 자기 지정
export function selfAssign(teamId, taskId) {
  return sendJson("POST", `/api/teams/${teamId}/tasks/${taskId}/self-assign`);
}

// ----- 담당자별 상태, 활동 기록 (L4) -----

// F-7 담당자별 상태 변경 (본인, 또는 팀장이 대신)
export function changeAssigneeStatus(teamId, taskId, userId, status) {
  return sendJson("PATCH", `/api/teams/${teamId}/tasks/${taskId}/assignees/${userId}/status`, { status: status });
}

// D-5 활동 기록. cursor: 직전 응답의 nextCursor
export function getActivity(teamId, cursor, size) {
  const params = [];
  if (cursor) {
    params.push("cursor=" + cursor);
  }
  if (size) {
    params.push("size=" + size);
  }
  let query = "";
  if (params.length > 0) {
    query = "?" + params.join("&");
  }
  return request(`/api/teams/${teamId}/activity${query}`, { method: "GET" });
}

// ----- 배정 제안 (L5) -----

// E-6 배정 제안 보내기 (팀장)
export function sendOffers(teamId, taskId, userIds) {
  return sendJson("POST", `/api/teams/${teamId}/tasks/${taskId}/offers`, { userIds: userIds });
}

// E-7 배정 제안 수락
export function acceptOffer(teamId, offerId) {
  return sendJson("POST", `/api/teams/${teamId}/offers/${offerId}/accept`);
}

// E-8 배정 제안 거절 (204)
export function rejectOffer(teamId, offerId) {
  return sendJson("POST", `/api/teams/${teamId}/offers/${offerId}/reject`);
}

// ----- 배너·팀 화면·대시보드 (L6, L7) -----

// D-1 배너·배지 (30초마다 다시 부릅니다, architecture T6)
export function getSummary(teamId) {
  return request(`/api/teams/${teamId}/summary`, { method: "GET" });
}

// D-6 팀 화면
export function getTeam(teamId) {
  return request(`/api/teams/${teamId}`, { method: "GET" });
}

// D-3 대시보드. member: 한 명을 고르면 그 사람 기준
export function getDashboard(teamId, member) {
  let query = "";
  if (member) {
    query = "?member=" + member;
  }
  return request(`/api/teams/${teamId}/dashboard${query}`, { method: "GET" });
}
