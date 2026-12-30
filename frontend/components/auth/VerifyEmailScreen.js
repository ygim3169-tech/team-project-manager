"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { ApiError, RETRY_MESSAGE, getMe, hasAccessToken, loginPath, logout, refreshAccessToken } from "@/lib/api";

// A3 이메일 인증 - 대기 상태 (ui-spec A3). 미인증 계정은 로그인해도 이 안내만 봅니다(F1-2).
// 인증 메일 발송(A-6)과 [인증 메일 다시 보내기](A-7)는 API가 아직 없어서 안내 문구와 [로그아웃]만 둡니다.
export default function VerifyEmailScreen() {
  const router = useRouter();
  const [me, setMe] = useState(null);
  const [message, setMessage] = useState("");

  useEffect(() => {
    async function start() {
      if (!hasAccessToken() && !(await refreshAccessToken())) {
        router.replace(loginPath("/verify-email", false));
        return;
      }
      loadMe();
    }
    start();
  }, []);

  async function loadMe() {
    try {
      const data = await getMe();
      if (data.emailVerified) {
        router.replace(data.lastTeamId ? `/teams/${data.lastTeamId}/home` : "/");
        return;
      }
      setMe(data);
    } catch (error) {
      setMessage(error instanceof ApiError ? error.message : RETRY_MESSAGE);
    }
  }

  async function handleLogout() {
    await logout();
    router.replace("/login");
  }

  return (
    <div className="page page--narrow">
      <h1 className="auth-brand">팀플랜</h1>
      <div className="block">
        <div className="block__body">
          {message && <div className="alert alert--danger" role="alert" style={{ marginBottom: "var(--space-4)" }}>{message}</div>}
          {!me && !message && <p className="sub" role="status">불러오는 중…</p>}
          {me && (
            <>
              <p className="field"><strong>{me.email}</strong> 계정의 이메일 인증이 필요합니다.</p>
              <div className="alert alert--info" style={{ marginBottom: "var(--space-4)" }}>
                인증 메일 보내기는 아직 준비 중입니다. 인증을 마치기 전에는 팀을 만들거나 참여할 수 없습니다.
              </div>
            </>
          )}
          <button className="btn btn--block" type="button" onClick={handleLogout}>로그아웃</button>
        </div>
      </div>
    </div>
  );
}
