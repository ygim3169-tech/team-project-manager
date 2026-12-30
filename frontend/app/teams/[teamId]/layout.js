import AuthGuard from "@/components/auth/AuthGuard";
import { TeamProvider } from "@/components/team/TeamContext";

// C0 팀 공통 틀 (architecture 2-2). 배너·배지(D-1)를 팀 화면들이 함께 쓰고 30초마다 다시 불러옵니다.
// 로그인한 사람만 봅니다. 토큰이 없으면 API를 부르기 전에 A1로 보냅니다(AuthGuard).
export default async function TeamLayout({ children, params }) {
  const { teamId } = await params;
  return (
    <AuthGuard>
      <TeamProvider teamId={teamId}>{children}</TeamProvider>
    </AuthGuard>
  );
}
