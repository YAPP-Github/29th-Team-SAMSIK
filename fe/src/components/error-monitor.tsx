"use client";

import { useEffect } from "react";

import { installGlobalErrorListeners } from "@/utils/error-report";

export default function ErrorMonitor() {
  useEffect(() => installGlobalErrorListeners(window), []);
  return null;
}
