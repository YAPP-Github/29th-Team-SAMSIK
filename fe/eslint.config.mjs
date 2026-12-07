import { defineConfig, globalIgnores } from "eslint/config";
import nextVitals from "eslint-config-next/core-web-vitals";
import nextTs from "eslint-config-next/typescript";
import betterTailwind from "eslint-plugin-better-tailwindcss";
import prettier from "eslint-config-prettier/flat";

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
  },

  // Prettier와 겹치는 서식 규칙을 끈다. 항상 마지막에 둔다.
  prettier,

  globalIgnores([".next/**", "out/**", "build/**", "next-env.d.ts", "src/lib/api/generated/**"]),
]);

export default eslintConfig;
