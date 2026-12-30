"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { ApiError, RETRY_MESSAGE, login } from "@/lib/api";
import { pathAfterLogin } from "@/components/auth/authNavigation";

// A1 로그인 (ui-spec A1, api-spec A-2, 프로토타입 #login)
// - 틀리면 "이메일 또는 비밀번호가 맞지 않습니다." (어느 쪽인지 알리지 않음)
// - 5번 연속 실패(429 LOGIN_LOCKED): 입력과 버튼을 막고 풀리는 시각까지 남은 시간을 1초마다 표시
// - 빈 입력: 입력란 아래 "입력해 주세요" (서버 fieldErrors)
export default function LoginScreen({ next, expired }) {
  const router = useRouter();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [message, setMessage] = useState("");
  const [lockedUntilMs, setLockedUntilMs] = useState(0);
  const [nowMs, setNowMs] = useState(0);
  const [busy, setBusy] = useState(false);

  const locked = lockedUntilMs > nowMs;

  // 잠금 중에만 1초마다 남은 시간을 다시 셉니다. 시간이 다 되면 다시 입력할 수 있습니다.
  useEffect(() => {
    if (lockedUntilMs === 0) {
      return undefined;
    }
    setNowMs(Date.now());
    const timer = setInterval(() => {
      const now = Date.now();
      setNowMs(now);
      if (now >= lockedUntilMs) {
        setLockedUntilMs(0);
        setMessage("");
      }
    }, 1000);
    return () => clearInterval(timer);
  }, [lockedUntilMs]);

  async function handleSubmit(event) {
    event.preventDefault();
    if (busy || locked) {
      return;
    }
    setBusy(true);
    setMessage("");
    setFieldErrors({});
    try {
      const data = await login(email, password);
      router.replace(pathAfterLogin(data.me, next));
      return;
    } catch (error) {
      showError(error);
    }
    setBusy(false);
  }

  function showError(error) {
    if (!(error instanceof ApiError)) {
      setMessage(RETRY_MESSAGE);
      return;
    }
    if (error.code === "VALIDATION_FAILED" && error.fieldErrors.length > 0) {
      const errors = {};
      for (const fieldError of error.fieldErrors) {
        errors[fieldError.field] = fieldError.message;
      }
      setFieldErrors(errors);
      return;
    }
    if (error.code === "LOGIN_LOCKED" && error.retryAfter) {
      setLockedUntilMs(new Date(error.retryAfter).getTime());
      setNowMs(Date.now());
    }
    setMessage(error.message);
  }

  let lockText = "";
  if (locked) {
    const seconds = Math.ceil((lockedUntilMs - nowMs) / 1000);
    const mm = String(Math.floor(seconds / 60)).padStart(2, "0");
    const ss = String(seconds % 60).padStart(2, "0");
    lockText = mm + ":" + ss;
  }

  return (
    <div className="page page--narrow">
      <h1 className="auth-brand">팀플랜</h1>
      <div className="block">
        <form className="block__body" onSubmit={handleSubmit} noValidate>
          {expired && !message && !locked && (
            <div className="alert alert--info" role="status" style={{ marginBottom: "var(--space-4)" }}>다시 로그인해 주세요.</div>
          )}
          {locked && (
            <div className="alert alert--danger" role="alert" style={{ marginBottom: "var(--space-4)" }}>
              로그인을 5번 실패했습니다. <strong className="num">{lockText}</strong> 뒤에 다시 시도할 수 있습니다.
            </div>
          )}
          {message && !locked && (
            <div className="alert alert--danger" role="alert" style={{ marginBottom: "var(--space-4)" }}>{message}</div>
          )}
          <label className="field">
            <span className="field__label">이메일</span>
            <input
              className={fieldErrors.email ? "input input--error" : "input"}
              type="email"
              autoComplete="email"
              value={email}
              disabled={locked}
              aria-invalid={fieldErrors.email ? "true" : "false"}
              onChange={(event) => setEmail(event.target.value)}
            />
            {fieldErrors.email && <span className="field__error">{fieldErrors.email}</span>}
          </label>
          <label className="field">
            <span className="field__label">비밀번호</span>
            <input
              className={fieldErrors.password ? "input input--error" : "input"}
              type="password"
              autoComplete="current-password"
              value={password}
              disabled={locked}
              aria-invalid={fieldErrors.password ? "true" : "false"}
              onChange={(event) => setPassword(event.target.value)}
            />
            {fieldErrors.password && <span className="field__error">{fieldErrors.password}</span>}
          </label>
          <button className="btn btn--primary btn--block" type="submit" disabled={busy || locked}>
            {busy ? "로그인 중…" : "로그인"}
          </button>
          <div className="auth-links">
            <Link href="/signup">회원가입</Link>
          </div>
        </form>
      </div>
    </div>
  );
}
