import { withSentryConfig } from "@sentry/nextjs/config";
import type { NextConfig } from "next";

/**
 * 정적 내보내기: `pnpm build` 결과(out/)를 S3 + CloudFront로 배포한다. 서버가 없다. (ADR 1 · 프레임워크·렌더링)
 * 쓸 수 없는 기능은 fe/AGENTS.md의 "렌더링"을 본다.
 * cacheComponents와 partialPrefetching은 정적 내보내기와 함께 쓸 수 없어 켜지 않는다.
 */
const nextConfig: NextConfig = {
  output: "export",
  images: { unoptimized: true },
  // AI 에이전트에게 Next 업그레이드(기본값: 보안 업데이트)를 권하는 AGENTS.md 안내를 끈다.
  // Next 업데이트 자체를 막지는 않는다. 업그레이드는 사람이 별도 PR로 판단한다.
  experimental: { agentUpgrade: false },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default withSentryConfig(nextConfig, {
  org: "neo1228",
  project: "samsik-fe",
  authToken: process.env.SENTRY_AUTH_TOKEN,
  silent: !process.env.CI,
  telemetry: false,
  sourcemaps: { delete: true },
  bundleSizeOptimizations: { excludeTracing: { client: true } },
});
