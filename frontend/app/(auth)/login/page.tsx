import type { Metadata } from "next";

import { LoginForm } from "@/components/auth/auth-form";

export const metadata: Metadata = { title: "Log in | Gold Trading Manager" };

export default function LoginPage() {
  return <LoginForm />;
}
