import { defineConfig } from "orval";

/** BE 명세에서 타입과 TanStack Query 훅을 생성한다. 실행: `pnpm api:generate` (ADR 3 · API 타입 생성) */
export default defineConfig({
  api: {
    input: "../be/spec/openapi.yaml",
    output: {
      target: "src/api/generated/client.ts",
      schemas: "src/api/generated/model",
      client: "react-query",
      httpClient: "fetch",
      clean: true,
      formatter: "prettier",
      override: {
        mutator: { path: "src/api/fetcher.ts", name: "fetcher" },
        // 훅의 data를 { data, status } 유니온이 아니라 응답 본문으로 받는다. 오류는 fetcher가 throw한다
        fetch: { includeHttpResponseReturnType: false },
      },
    },
  },
});
