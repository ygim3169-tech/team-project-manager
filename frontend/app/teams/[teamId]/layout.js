import { TeamProvider } from "@/components/team/TeamContext";

// C0 팀 공통 틀 (architecture 2-2). 배너·배지(D-1)를 팀 화면들이 함께 쓰고 30초마다 다시 불러옵니다.
export default async function TeamLayout({ children, params }) {
  const { teamId } = await params;
  return <TeamProvider teamId={teamId}>{children}</TeamProvider>;
}
