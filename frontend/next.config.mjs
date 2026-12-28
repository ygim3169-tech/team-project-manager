/** @type {import('next').NextConfig} */
const nextConfig = {
  // 화면 코드는 /api/... 상대 경로만 씁니다. 백엔드 주소는 여기에만 둡니다(architecture 8-2).
  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${process.env.BACKEND_URL}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;
