"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { logout } from "@/lib/api";
import { useTeam } from "@/components/team/TeamContext";
import { levelBadgeClass, levelBannerClass, remainingTime } from "@/lib/format";

// C0 팀 공통 틀: 상단바 → 탭 → 배너 → 도구줄 (ui-spec C0, design-guide 위쪽 고정 영역).
// 도구줄은 화면마다 다르므로 children으로 받습니다.
// 투표·칸반 탭은 해당 기능 단계(L8, L12)까지 숨깁니다. 팀 전환은 팀 목록(B-1) 단계에서 붙입니다.
// [로그아웃]: 서버가 이 기기의 Refresh 토큰을 무효로 하고(A-4), 화면은 메모리의 Access 토큰을 버린 뒤 A1로 갑니다.

const MAX_BANNERS = 2; // 배너는 최대 2줄 (ui-spec 1-3)

export default function AppHead({ children }) {
  const { teamId, summary, isLeader, nowMs } = useTeam();
  const pathname = usePathname();
  const router = useRouter();
  const base = `/teams/${teamId}`;

  const tabs = [
    { href: base + "/home", label: "홈" },
    { href: base + "/dashboard", label: "대시보드" },
    { href: base + "/activity", label: "활동 기록" },
    { href: base + "/team", label: "팀" },
  ];

  let me = "";
  let teamName = "";
  if (summary) {
    me = summary.me.displayName + " · " + (summary.me.role === "LEADER" ? "팀장" : "팀원");
    teamName = summary.team.name;
  }

  const banners = summary ? buildBanners(summary, base, nowMs) : [];
  const shownBanners = banners.slice(0, MAX_BANNERS);
  const moreBanners = banners.slice(MAX_BANNERS);

  return (
    <div className="app-head">
      <header className="topbar">
        <span className="topbar__brand">팀플랜</span>
        {teamName && <strong>{teamName}</strong>}
        <span className="topbar__user">{me}</span>
        <button className="btn btn--link" type="button" onClick={() => handleLogout(router)}>로그아웃</button>
      </header>
      <nav className="tabs" aria-label="팀 메뉴">
        {tabs.map((tab) => (
          <TabLink key={tab.href} href={tab.href} active={pathname === tab.href}>{tab.label}</TabLink>
        ))}
        {isLeader && (
          <TabLink href={base + "/inbox"} active={pathname === base + "/inbox"}>
            요청함
            {summary.badges.inbox > 0 && (
              <span className={levelBadgeClass(summary.badges.inboxLevel)}>{summary.badges.inbox}</span>
            )}
          </TabLink>
        )}
      </nav>
      {banners.length > 0 && (
        <div className="banners">
          {shownBanners.map((banner) => <BannerView key={banner.key} banner={banner} />)}
          {moreBanners.length > 0 && (
            <details className="banner-more">
              <summary>외 {moreBanners.length}건 ▾</summary>
              {moreBanners.map((banner) => <BannerView key={banner.key} banner={banner} />)}
            </details>
          )}
        </div>
      )}
      {children}
    </div>
  );
}

async function handleLogout(router) {
  await logout();
  router.replace("/login");
}

function TabLink({ href, active, children }) {
  return (
    <Link className={active ? "tab is-active" : "tab"} href={href} aria-current={active ? "page" : undefined}>
      {children}
    </Link>
  );
}

function BannerView({ banner }) {
  if (!banner.href) {
    return <div className={banner.className}>{banner.content}</div>;
  }
  return (
    <Link className={banner.className} href={banner.href}>
      {banner.content}
      <span className="banner__go">{banner.go}</span>
    </Link>
  );
}

// 서버가 준 순서(배정 제안 → 처리할 요청 → 투표 → 팀장 교체·공백)를 그대로 씁니다.
function buildBanners(summary, base, nowMs) {
  const banners = [];
  for (const banner of summary.banners) {
    if (banner.type === "OFFER") {
      const remaining = remainingTime(banner.deadline, nowMs);
      banners.push({
        key: "OFFER",
        className: "banner banner--danger",
        href: base + "/home#home-offers",
        go: "응답하기",
        content: <>배정 제안 {banner.count}건. 24시간 안에 응답하지 않으면 팀에서 자동으로 퇴출됩니다. 남은 시간 <strong>{remaining.text}</strong></>,
      });
    } else if (banner.type === "INBOX") {
      const remaining = remainingTime(banner.deadline, nowMs);
      banners.push({
        key: "INBOX",
        className: levelBannerClass(remaining.level),
        href: base + "/inbox",
        go: "요청함",
        content: <>처리할 요청 {banner.count}건 · 가장 급한 요청 남은 <strong>{remaining.text}</strong>. 12시간이 지나면 팀원 투표로 넘어갑니다</>,
      });
    } else if (banner.type === "NO_LEADER") {
      banners.push({
        key: "NO_LEADER",
        className: "banner banner--info",
        href: null,
        content: <>팀장이 없어서 담당 요청과 요청 접수는 팀원 투표로 처리됩니다</>,
      });
    }
  }
  return banners;
}
