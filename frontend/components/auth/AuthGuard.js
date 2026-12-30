"use client";

import { useEffect, useState } from "react";
import { usePathname, useRouter } from "next/navigation";
import { hasAccessToken, loginPath, refreshAccessToken } from "@/lib/api";

// 로그인한 사람만 보는 화면을 감쌉니다(ui-spec E3).
// Access 토큰은 메모리에만 있으므로, 새로 고침하거나 창을 다시 열면 Refresh 쿠키로 먼저 다시 받습니다(A-3).
// 재발급도 안 되면(로그아웃, 14일 지남) A1로 보내고, 로그인하면 지금 주소(next)로 돌아옵니다.
export default function AuthGuard({ children }) {
  const router = useRouter();
  const pathname = usePathname();
  const [allowed, setAllowed] = useState(false);

  useEffect(() => {
    let cancelled = false;
    async function check() {
      if (hasAccessToken()) {
        setAllowed(true);
        return;
      }
      setAllowed(false);
      const refreshed = await refreshAccessToken();
      if (cancelled) {
        return;
      }
      if (refreshed) {
        setAllowed(true);
      } else {
        router.replace(loginPath(pathname + window.location.search, false));
      }
    }
    check();
    return () => {
      cancelled = true;
    };
  }, [pathname]);

  if (!allowed) {
    return <p className="sub page" role="status">로그인 확인 중…</p>;
  }
  return children;
}
