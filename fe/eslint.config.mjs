import { defineConfig, globalIgnores } from "eslint/config";
import nextVitals from "eslint-config-next/core-web-vitals";
import nextTs from "eslint-config-next/typescript";
import betterTailwind from "eslint-plugin-better-tailwindcss";
import prettier from "eslint-config-prettier/flat";
import { existsSync, readdirSync } from "node:fs";

// 도메인 목록: src/domains 아래 폴더 이름
const domains = existsSync("src/domains")
  ? readdirSync("src/domains", { withFileTypes: true })
      .filter((d) => d.isDirectory())
      .map((d) => d.name)
  : [];

const eslintConfig = defineConfig([
  ...nextVitals,
  ...nextTs,

  // Tailwind: 토큰(globals.css @theme)에 없는 클래스는 에러 (ADR 4 · Lint)
  // 클래스 정렬은 Prettier 플러그인이 맡으므로 correctness 규칙만 켠다.
  {
    files: ["**/*.{js,jsx,ts,tsx}"],
    ...betterTailwind.configs.correctness,
    settings: {
      "better-tailwindcss": {
        entryPoint: "src/app/globals.css",
      },
    },
    rules: {
      ...betterTailwind.configs.correctness.rules,
      // 임의 값(bg-[#123456], w-[13px])으로 토큰을 우회하지 않는다
      "better-tailwindcss/no-restricted-classes": [
        "error",
        {
          restrict: [
            {
              pattern: "\\[[^\\]]*\\](\\/[^:]*)?$",
              message: "임의 값 대신 globals.css @theme의 토큰을 쓰세요.",
            },
          ],
        },
      ],
    },
  },

  // 의존 방향 (fe/AGENTS.md "코드 원칙")
  // - 도메인은 다른 도메인을 import하지 않는다.
  // - 여러 도메인이 같이 쓰는 코드(src/ 최상위)는 도메인을 import하지 않는다. 도메인을 조합하는 곳은 src/app이다.
  {
    files: ["src/**/*.{ts,tsx}"],
    rules: {
      "import/no-restricted-paths": [
        "error",
        {
          zones: [
            ...domains.map((name) => ({
              target: `./src/domains/${name}`,
              from: "./src/domains",
              except: [`./${name}`],
              message:
                "다른 도메인을 import하지 않습니다. 같이 쓰는 코드는 src/ 최상위로 옮기세요.",
            })),
            {
              target: ["./src/!(app|domains)/**/*"],
              from: "./src/domains",
              message: "공통 코드는 도메인을 import하지 않습니다.",
            },
          ],
        },
      ],
    },
  },

  // Prettier와 겹치는 서식 규칙을 끈다. 항상 마지막에 둔다.
  prettier,

  globalIgnores([".next/**", "out/**", "next-env.d.ts", "src/api/generated/**"]),
]);

export default eslintConfig;
