const measurementId = process.env.NEXT_PUBLIC_GA_MEASUREMENT_ID;
const appEnv = process.env.NEXT_PUBLIC_APP_ENV;

type EventParams = Record<string, string | number | boolean>;
type Gtag = (...args: unknown[]) => void;

declare global {
  interface Window {
    dataLayer?: unknown[];
    gtag?: Gtag;
  }
}

let initialized = false;
let lastRouteKey: string | undefined;
let lastPageLocation: string | undefined;
let pageReferrer = "";

function isEnabled() {
  return (
    typeof window !== "undefined" &&
    (appEnv === "development" || appEnv === "production") &&
    /^G-[A-Z0-9]+$/.test(measurementId ?? "")
  );
}

function getPageContext() {
  const { origin, pathname } = window.location;
  return {
    page_location: origin + pathname,
    page_referrer: pageReferrer,
    page_title: pathname,
  };
}

function getInitialReferrer() {
  try {
    return new URL(document.referrer).origin;
  } catch {
    return "";
  }
}

function initAnalytics() {
  if (!isEnabled()) return false;
  if (initialized) return true;

  pageReferrer = getInitialReferrer();
  window.dataLayer ??= [];
  window.gtag ??= function () {
    // GA's standard command queue uses the arguments object.
    // eslint-disable-next-line prefer-rest-params
    window.dataLayer?.push(arguments);
  };

  // Set global defaults before initialization so the Google tag cannot send
  // its default page_view with an unsanitized URL.
  window.gtag("set", "send_page_view", false);
  window.gtag("set", {
    allow_google_signals: false,
    allow_ad_personalization_signals: false,
    ...getPageContext(),
  });
  window.gtag("js", new Date());
  window.gtag("config", measurementId);

  const script = document.createElement("script");
  script.async = true;
  script.src = `https://www.googletagmanager.com/gtag/js?id=${measurementId}`;
  document.head.appendChild(script);
  initialized = true;

  return true;
}

export function trackPageView(routeKey: string) {
  if (!initAnalytics() || lastRouteKey === routeKey) return;

  if (lastPageLocation) pageReferrer = lastPageLocation;
  const context = getPageContext();
  window.gtag?.("set", context);
  window.gtag?.("event", "page_view", {
    ...context,
    send_to: measurementId,
  });
  lastRouteKey = routeKey;
  lastPageLocation = context.page_location;
}

/** Pass only predefined, non-identifying event names and parameters. */
export function trackEvent(eventName: string, params: EventParams = {}) {
  if (!/^[a-z][a-z0-9_]{0,39}$/.test(eventName) || eventName === "page_view" || !initAnalytics()) {
    return;
  }

  window.gtag?.("event", eventName, {
    ...params,
    ...getPageContext(),
    send_to: measurementId,
  });
}
