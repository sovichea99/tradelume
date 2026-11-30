"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useLayoutEffect } from "react";
import { useForm, useWatch } from "react-hook-form";

import { AuthField } from "@/components/auth/auth-field";
import { CastingMold } from "@/components/auth/casting-mold";
import { Button } from "@/components/ui/button";
import { FieldError, FieldGroup } from "@/components/ui/field";
import { api, type LoginInput, type RegisterInput } from "@/lib/api";
import { showFormError } from "@/lib/auth/form-error";
import { safeNext } from "@/lib/auth/redirect";
import { loginSchema, registerSchema } from "@/lib/auth/schemas";
import { useSession } from "@/lib/auth/session";

export function LoginForm() {
  const form = useForm<LoginInput>({ resolver: zodResolver(loginSchema), defaultValues: { email: "", password: "" } });
  const { errors } = form.formState;
  const values = useWatch({ control: form.control });
  const login = useMutation({
    mutationFn: api.login,
    onError: (error) => showFormError(error, ["email", "password"], form.setError),
  });
  useClearWhenHidden(form.reset);
  useLeaveWhenAuthenticated();

  return (
    <Layout
      title="Log in"
      level={filled(loginSchema, values)}
      state={login.isPending || login.isSuccess ? "pouring" : login.isError ? "refused" : "filling"}
      other={
        <>
          New here? <LinkTo href="/register">Create an account</LinkTo>
        </>
      }
    >
      {/* POST keeps the password out of the URL if the form is sent before the page is ready. */}
      <form method="post" noValidate onSubmit={form.handleSubmit((input) => login.mutate(input))}>
        <FieldGroup>
          <AuthField id="login-email" label="Email" type="email" autoComplete="username" error={errors.email?.message} {...form.register("email")} />
          <AuthField
            id="login-password"
            label="Password"
            type="password"
            autoComplete="current-password"
            error={errors.password?.message}
            {...form.register("password")}
          />
          <FieldError>{errors.root?.message}</FieldError>
          <Submit pending={login.isPending} label="Log in" pendingLabel="Logging in" />
        </FieldGroup>
      </form>
    </Layout>
  );
}

export function RegisterForm() {
  const form = useForm<RegisterInput>({
    resolver: zodResolver(registerSchema),
    defaultValues: { displayName: "", email: "", password: "" },
  });
  const { errors } = form.formState;
  const values = useWatch({ control: form.control });
  const register = useMutation({
    mutationFn: api.register,
    onError: (error) => {
      if ("code" in error && error.code === "CONFLICT") {
        form.setError("email", { message: error.message }, { shouldFocus: true });
      } else {
        showFormError(error, ["displayName", "email", "password"], form.setError);
      }
    },
  });
  useClearWhenHidden(form.reset);
  useLeaveWhenAuthenticated();

  return (
    <Layout
      title="Create your account"
      level={filled(registerSchema, values)}
      state={register.isPending || register.isSuccess ? "pouring" : register.isError ? "refused" : "filling"}
      other={
        <>
          Already registered? <LinkTo href="/login">Log in</LinkTo>
        </>
      }
    >
      <form method="post" noValidate onSubmit={form.handleSubmit((input) => register.mutate(input))}>
        <FieldGroup>
          <AuthField id="register-name" label="Name" autoComplete="name" error={errors.displayName?.message} {...form.register("displayName")} />
          <AuthField id="register-email" label="Email" type="email" autoComplete="username" error={errors.email?.message} {...form.register("email")} />
          <AuthField
            id="register-password"
            label="Password"
            type="password"
            autoComplete="new-password"
            hint="At least 8 characters."
            error={errors.password?.message}
            {...form.register("password")}
          />
          <FieldError>{errors.root?.message}</FieldError>
          <Submit pending={register.isPending} label="Create account" pendingLabel="Creating account" />
        </FieldGroup>
      </form>
    </Layout>
  );
}

type LayoutProps = {
  title: string;
  level: number;
  state: React.ComponentProps<typeof CastingMold>["state"];
  other: React.ReactNode;
  children: React.ReactNode;
};

function Layout({ title, level, state, other, children }: LayoutProps) {
  return (
    <div className="grid flex-1 items-center gap-12 py-10 lg:grid-cols-2 lg:gap-16">
      <div className="mx-auto flex w-full max-w-md flex-col gap-8 panel p-6 motion-safe:animate-rise sm:p-10">
        <h1 className="font-heading text-4xl font-semibold tracking-tight">{title}</h1>
        {children}
        <p className="text-sm text-muted-foreground">{other}</p>
      </div>
      <div className="flex justify-center max-lg:hidden">
        <CastingMold level={level} state={state} />
      </div>
    </div>
  );
}

function Submit({ pending, label, pendingLabel }: { pending: boolean; label: string; pendingLabel: string }) {
  return (
    <Button type="submit" disabled={pending} className="h-11 w-full text-base">
      {pending ? `${pendingLabel}…` : label}
    </Button>
  );
}

function LinkTo({ href, children }: { href: "/login" | "/register"; children: React.ReactNode }) {
  return (
    <Link href={href} className="font-medium text-foreground underline decoration-gold decoration-2 underline-offset-4">
      {children}
    </Link>
  );
}

type ObjectSchema = { shape: Record<string, { safeParse: (value: unknown) => { success: boolean } }> };

/** The share of fields that are valid. */
function filled(schema: ObjectSchema, values: Record<string, unknown>): number {
  const fields = Object.entries(schema.shape);
  return fields.filter(([name, field]) => field.safeParse(values[name]).success).length / fields.length;
}

/** Next.js keeps hidden pages in memory. A password must not stay in one. */
function useClearWhenHidden(reset: () => void) {
  useLayoutEffect(() => () => reset(), [reset]);
}

function useLeaveWhenAuthenticated() {
  const session = useSession();
  const router = useRouter();
  useEffect(() => {
    if (session.status === "unknown") void api.restoreSession();
    if (session.status === "authenticated") router.replace(safeNext(window.location.search, window.location.origin));
  }, [session.status, router]);
}
