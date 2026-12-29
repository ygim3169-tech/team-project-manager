import { redirect } from "next/navigation";

// 로그인·팀 선택 단계 전까지는 개발용 가상 데이터의 팀 1(캡스톤 디자인 3조) 홈으로 보냅니다.
const DEV_TEAM_ID = 1;

export default function RootPage() {
  redirect(`/teams/${DEV_TEAM_ID}/home`);
}
