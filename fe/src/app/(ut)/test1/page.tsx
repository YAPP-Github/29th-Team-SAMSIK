"use client";

import { useRouter } from "next/navigation";
import { LoginView } from "@/domains/auth/LoginView";

export default function Test1Page() {
  const router = useRouter();
  return <LoginView onStart={() => router.push("/test1/profile")} />;
}
