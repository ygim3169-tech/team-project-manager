import LoginScreen from "@/components/auth/LoginScreen";

// A1 로그인. next: 로그인 뒤 돌아갈 주소, expired=1: "다시 로그인해 주세요." (ui-spec E3)
export default async function LoginPage({ searchParams }) {
  const params = await searchParams;
  const next = typeof params.next === "string" ? params.next : null;
  return <LoginScreen next={next} expired={params.expired === "1"} />;
}
