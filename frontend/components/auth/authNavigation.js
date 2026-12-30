import { safeNextPath } from "@/lib/api";

// 로그인 뒤 갈 화면 (ui-spec A1 "동작 후 화면", api-spec A-5 화면 이동 규칙)
// - 미인증 계정: A3 인증 대기
// - 돌아갈 주소(next)가 있으면 그곳 (E3 "로그인 후 원래 가려던 화면")
// - 마지막에 본 팀이 있으면 그 팀 홈
// - 그 밖: "/" (팀 목록 B2 전까지는 개발 임시값 팀 1로 보냄, development-plan 2장)
export function pathAfterLogin(me, next) {
  if (!me.emailVerified) {
    return "/verify-email";
  }
  const nextPath = safeNextPath(next);
  if (nextPath && nextPath !== "/login" && nextPath !== "/signup") {
    return nextPath;
  }
  if (me.lastTeamId) {
    return `/teams/${me.lastTeamId}/home`;
  }
  return "/";
}
