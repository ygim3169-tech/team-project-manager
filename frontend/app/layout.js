import "../styles/styles.css";

export const metadata = {
  title: "팀플랜",
  description: "팀 프로젝트 업무 분담·진행 관리",
};

export default function RootLayout({ children }) {
  return (
    <html lang="ko">
      <body>{children}</body>
    </html>
  );
}
