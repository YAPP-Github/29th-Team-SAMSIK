import * as Sentry from "@sentry/nextjs";

import { filterSentryEvent } from "@/utils/sentry-filter";

const dsn = process.env.NEXT_PUBLIC_SENTRY_DSN;

// 이번 단계는 개발 서버의 정적 빌드만 활성화한다. 운영은 DEV 검증 후 결정한다.
Sentry.init({
  dsn,
  enabled:
    process.env.NODE_ENV === "production" &&
    process.env.NEXT_PUBLIC_APP_ENV === "development" &&
    Boolean(dsn),
  environment: "dev",
  maxBreadcrumbs: 0,
  dataCollection: {
    userInfo: false,
    cookies: false,
    httpHeaders: false,
    httpBodies: [],
    urlQueryParams: false,
    stackFrameVariables: false,
  },
  beforeSend: filterSentryEvent,
});
