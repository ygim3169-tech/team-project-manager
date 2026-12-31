// 백엔드 API 요청 묶음 (architecture 2-2, 8-2).
// 주소는 .env.local의 NEXT_PUBLIC_API_BASE_URL입니다. 빌드할 때 값이 코드에 들어가므로 이 이름 그대로 읽어야 합니다.
const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL;

// 서버·네트워크 오류일 때 보여 줄 문구 (ui-spec 6장 E7)
export const RETRY_MESSAGE = "잠시 후 다시 시도해 주세요.";

// 실패한 요청. 서버의 오류 응답(api-spec 0-4)을 그대로 담습니다.
// status가 0이면 서버에 닿지 못한 경우(네트워크 오류)입니다.
// retryAfter: 429(로그인 잠금)일 때 다시 시도할 수 있는 시각 문자열, 그 밖에는 null
export class ApiError extends Error {
  constructor(status, code, message, fieldErrors, retryAfter) {
    super(message);
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
    this.retryAfter = retryAfter || null;
  }
}

// ----- Access 토큰 (architecture 7장, api-spec 0-2) -----
// Access 토큰은 메모리(이 모듈의 변수)에만 둡니다. localStorage·sessionStorage에 두지 않습니다.
// 새로 고침하거나 창을 다시 열면 사라지므로, 서버가 준 Refresh 토큰 쿠키(HttpOnly, 14일)로 다시 받습니다(A-3).
// 화면 코드는 Refresh 토큰을 읽을 수 없고, 브라우저가 /api/auth 요청에만 자동으로 실어 보냅니다.
let accessToken = null;
// 재발급이 동시에 여러 번 일어나지 않게 진행 중인 요청을 함께 씁니다.
// (같은 토큰으로 두 번 재발급하면 서버가 탈취로 보고 모든 토큰을 무효로 합니다.)
let refreshPromise = null;

export function setAccessToken(token) {
  accessToken = token;
}

export function clearAccessToken() {
  accessToken = null;
}

export function hasAccessToken() {
  return accessToken !== null;
}

// 로그인 화면 주소. next: 로그인 뒤 돌아갈 지금 주소, expired: "다시 로그인해 주세요." 안내 (ui-spec E3)
export function loginPath(next, expired) {
  const params = [];
  if (next) {
    params.push("next=" + encodeURIComponent(next));
  }
  if (expired) {
    params.push("expired=1");
  }
  return "/login" + (params.length > 0 ? "?" + params.join("&") : "");
}

// 로그인 뒤 이동할 주소로 쓸 수 있는지. 주소창에서 온 값이라 이 사이트 안의 경로("/..."로 시작)만 받습니다.
export function safeNextPath(next) {
  if (typeof next !== "string" || !next.startsWith("/") || next.startsWith("//") || next.includes("\\")) {
    return null;
  }
  return next;
}

// A-3 Access 토큰 재발급. Refresh 쿠키로 새 Access 토큰을 받아 메모리에 둡니다. 성공하면 true, 실패하면 false
export function refreshAccessToken() {
  if (refreshPromise) {
    return refreshPromise;
  }
  refreshPromise = requestRefresh();
  refreshPromise.finally(() => {
    refreshPromise = null;
  });
  return refreshPromise;
}

async function requestRefresh() {
  try {
    const data = await request("/api/auth/refresh", { method: "POST", credentials: "include" }, true);
    setAccessToken(data.accessToken);
    return true;
  } catch (error) {
    clearAccessToken();
    return false;
  }
}

// 재발급도 실패한 401 → 토큰을 버리고 A1로 갑니다(E3). 다시 로그인하면 지금 화면으로 돌아옵니다.
function goToLoginAgain() {
  clearAccessToken();
  if (typeof window === "undefined" || window.location.pathname === "/login") {
    return;
  }
  const here = window.location.pathname + window.location.search;
  window.location.replace(loginPath(here, true));
}

// 가입·로그인·재발급·로그아웃은 Access 토큰 없이 부르고(publicRequest), 401을 받아도 그대로 오류로 돌려줍니다.
// 그 밖의 요청이 401이면 재발급(A-3)을 한 번 시도하고, 성공하면 원래 요청을 다시 보냅니다(api-spec 0-2).
async function request(path, options, publicRequest, retried) {
  if (!API_BASE_URL) {
    throw new ApiError(0, "CONFIG_MISSING", "NEXT_PUBLIC_API_BASE_URL이 설정되지 않았습니다. frontend/.env.local을 확인해 주세요.", []);
  }

  const sendOptions = { ...options, headers: { ...(options.headers || {}) } };
  if (accessToken && !publicRequest) {
    sendOptions.headers.Authorization = "Bearer " + accessToken;
  }

  let response;
  try {
    response = await fetch(API_BASE_URL + path, sendOptions);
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
    if (response.status === 401 && !publicRequest) {
      if (!retried && (await refreshAccessToken())) {
        return request(path, options, publicRequest, true);
      }
      goToLoginAgain();
    }
    if (body && body.code) {
      throw new ApiError(response.status, body.code, body.message || RETRY_MESSAGE, body.fieldErrors || [], body.retryAfter);
    }
    throw new ApiError(response.status, "INTERNAL_ERROR", RETRY_MESSAGE, []);
  }
  if (body === null) {
    throw new ApiError(response.status, "INTERNAL_ERROR", RETRY_MESSAGE, []);
  }
  return body;
}

// ----- 계정 (api-spec A) -----

// A-1 가입 → 201 { userId, email, displayName, emailVerified, ... }. 가입만으로는 로그인하지 않습니다.
export function signup(form) {
  return request("/api/auth/signup", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(form),
  }, true);
}

// A-2 로그인 → { accessToken, accessTokenExpiresAt, me }. 성공하면 Access 토큰을 메모리에 두고,
// 응답의 Refresh 토큰 쿠키를 브라우저가 저장하도록 credentials를 켭니다.
export async function login(email, password) {
  const data = await request("/api/auth/login", {
    method: "POST",
    credentials: "include",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email: email, password: password }),
  }, true);
  setAccessToken(data.accessToken);
  return data;
}

// A-5 내 정보
export function getMe() {
  return request("/api/auth/me", { method: "GET" });
}

// A-4 로그아웃 (C0 상단바, A3). 서버가 이 기기의 Refresh 토큰을 무효로 하고 쿠키를 지웁니다.
// 서버에 닿지 못해도 메모리의 Access 토큰은 버립니다.
export async function logout() {
  try {
    await request("/api/auth/logout", { method: "POST", credentials: "include" }, true);
  } catch (error) {
    // 로그아웃은 실패해도 화면에서는 로그인 화면으로 보냅니다.
  }
  clearAccessToken();
}

// B-2 마지막에 본 팀 저장 `PUT /api/me/last-team` (204). 로그인 뒤 이동(A-5 lastTeamId)에 쓰입니다.
export function saveLastTeam(teamId) {
  return sendJson("PUT", "/api/me/last-team", { teamId: Number(teamId) });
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
