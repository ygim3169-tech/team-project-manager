"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { ApiError, RETRY_MESSAGE, login, signup } from "@/lib/api";
import { pathAfterLogin } from "@/components/auth/authNavigation";

// A2 회원가입 (ui-spec A2, api-spec A-1)
// - 오류는 해당 입력란 아래에 보여 주고 입력값을 그대로 둡니다.
// - 이미 가입된 이메일(409 EMAIL_TAKEN): 이메일 입력란 아래 문구 + [로그인] 링크
// - 가입에 성공하면 같은 입력으로 로그인(A-2)하고, 미인증 계정이므로 A3로 갑니다(api-spec A-1 처리).
export default function SignupScreen() {
  const router = useRouter();
  const [form, setForm] = useState({ email: "", password: "", displayName: "" });
  const [fieldErrors, setFieldErrors] = useState({});
  const [emailTaken, setEmailTaken] = useState(false);
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);

  function change(name, value) {
    setForm({ ...form, [name]: value });
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (busy) {
      return;
    }
    setBusy(true);
    setMessage("");
    setFieldErrors({});
    setEmailTaken(false);

    try {
      await signup(form);
    } catch (error) {
      showSignupError(error);
      setBusy(false);
      return;
    }

    // 계정은 만들어졌습니다. 로그인에 실패하면 A1에서 다시 로그인하게 합니다.
    try {
      const data = await login(form.email, form.password);
      router.replace(pathAfterLogin(data.me, null));
    } catch (error) {
      router.replace("/login");
    }
  }

  function showSignupError(error) {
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
    if (error.code === "EMAIL_TAKEN") {
      setFieldErrors({ email: error.message });
      setEmailTaken(true);
      return;
    }
    setMessage(error.message);
  }

  return (
    <div className="page page--narrow">
      <h1 className="auth-brand">팀플랜</h1>
      <div className="block">
        <form className="block__body" onSubmit={handleSubmit} noValidate>
          {message && (
            <div className="alert alert--danger" role="alert" style={{ marginBottom: "var(--space-4)" }}>{message}</div>
          )}
          <label className="field">
            <span className="field__label">이메일</span>
            <input
              className={fieldErrors.email ? "input input--error" : "input"}
              type="email"
              autoComplete="email"
              value={form.email}
              aria-invalid={fieldErrors.email ? "true" : "false"}
              onChange={(event) => change("email", event.target.value)}
            />
            {fieldErrors.email && (
              <span className="field__error">
                {fieldErrors.email}
                {emailTaken && <>{" "}<Link href="/login">로그인</Link></>}
              </span>
            )}
          </label>
          <label className="field">
            <span className="field__label">비밀번호</span>
            <input
              className={fieldErrors.password ? "input input--error" : "input"}
              type="password"
              autoComplete="new-password"
              value={form.password}
              aria-invalid={fieldErrors.password ? "true" : "false"}
              onChange={(event) => change("password", event.target.value)}
            />
            {fieldErrors.password
              ? <span className="field__error">{fieldErrors.password}</span>
              : <span className="field__hint">8자 이상, 영문과 숫자 포함</span>}
          </label>
          <label className="field">
            <span className="field__label">표시 이름</span>
            <input
              className={fieldErrors.displayName ? "input input--error" : "input"}
              type="text"
              autoComplete="nickname"
              value={form.displayName}
              aria-invalid={fieldErrors.displayName ? "true" : "false"}
              onChange={(event) => change("displayName", event.target.value)}
            />
            {fieldErrors.displayName
              ? <span className="field__error">{fieldErrors.displayName}</span>
              : <span className="field__hint">2~20자</span>}
          </label>
          <button className="btn btn--primary btn--block" type="submit" disabled={busy}>
            {busy ? "가입하는 중…" : "가입하기"}
          </button>
          <div className="auth-links">
            <Link href="/login">로그인</Link>
          </div>
        </form>
      </div>
    </div>
  );
}
