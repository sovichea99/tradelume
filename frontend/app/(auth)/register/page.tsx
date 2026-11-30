import type { Metadata } from "next";

import { RegisterForm } from "@/components/auth/auth-form";

export const metadata: Metadata = { title: "Create account | Gold Trading Manager" };

export default function RegisterPage() {
  return <RegisterForm />;
}
