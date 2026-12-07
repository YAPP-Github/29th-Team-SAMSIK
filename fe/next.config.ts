import type { NextConfig } from "next";

/**
 * 정적 내보내기: `pnpm build` 결과(out/)를 S3 + CloudFront로 배포한다. 서버가 없다. (ADR 1 · 프레임워크·렌더링)
 * 쓸 수 없는 기능은 fe/AGENTS.md의 "렌더링"을 본다.
 * cacheComponents와 partialPrefetching은 정적 내보내기와 함께 쓸 수 없어 켜지 않는다.
 */
const nextConfig: NextConfig = {
  output: "export",
  images: { unoptimized: true },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
