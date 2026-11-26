import { useEffect, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { GraduationCap, Lock, Mail, User, X } from "lucide-react";
import { AnimatePresence, motion } from "motion/react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { api, getApiErrorMessage } from "@/lib/api";
import { useAuthStore } from "@/stores/authStore";
import type { AuthResponse } from "@/types/auth";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";

const registerSchema = z.object({
  email: z.string().email("Enter a valid email"),
  username: z
    .string()
    .min(3, "Username must be at least 3 characters")
    .max(50)
    .regex(/^[a-zA-Z0-9._-]+$/, "Letters, digits, dots, underscores, and hyphens only"),
  password: z.string().min(8, "Password must be at least 8 characters"),
  role: z.enum(["STUDENT", "TUTOR"]),
});

const loginSchema = z.object({
  identifier: z.string().min(1, "Email or username is required"),
  password: z.string().min(1, "Password is required"),
});

type RegisterValues = z.infer<typeof registerSchema>;
type LoginValues = z.infer<typeof loginSchema>;

interface AuthModalProps {
  open: boolean;
  mode: "login" | "register";
  defaultRole?: "STUDENT" | "TUTOR";
  onClose: () => void;
  onSwitchMode: (mode: "login" | "register") => void;
  onSuccess?: () => void;
}

export function AuthModal({
  open,
  mode,
  defaultRole = "STUDENT",
  onClose,
  onSwitchMode,
  onSuccess,
}: AuthModalProps) {
  const [serverError, setServerError] = useState<string | null>(null);
  const setSession = useAuthStore((s) => s.setSession);

  const registerForm = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: { email: "", username: "", password: "", role: defaultRole },
  });

  const loginForm = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { identifier: "", password: "" },
  });

  useEffect(() => {
    registerForm.setValue("role", defaultRole);
  }, [defaultRole, registerForm]);

  useEffect(() => {
    setServerError(null);
  }, [mode, open]);

  useEffect(() => {
    if (!open) return;
    function onKeyDown(e: KeyboardEvent) {
      if (e.key === "Escape") onClose();
    }
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  async function handleRegister(values: RegisterValues) {
    setServerError(null);
    try {
      const res = await api.post<AuthResponse>("/auth/register", values);
      setSession(res.data.accessToken, res.data.user);
      onClose();
      onSuccess?.();
    } catch (err) {
      setServerError(getApiErrorMessage(err, "Registration failed"));
    }
  }

  async function handleLogin(values: LoginValues) {
    setServerError(null);
    try {
      const res = await api.post<AuthResponse>("/auth/login", values);
      setSession(res.data.accessToken, res.data.user);
      onClose();
      onSuccess?.();
    } catch (err) {
      setServerError(getApiErrorMessage(err, "Invalid email/username or password"));
    }
  }

  const selectedRole = registerForm.watch("role");

  return (
    <AnimatePresence>
      {open && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs"
          role="dialog"
          aria-modal="true"
          aria-labelledby="auth-modal-title"
          onClick={(e) => {
            if (e.target === e.currentTarget) onClose();
          }}
        >
          <motion.div
            initial={{ opacity: 0, scale: 0.96, y: 12 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            exit={{ opacity: 0, scale: 0.96, y: 12 }}
            transition={{ duration: 0.18 }}
            className="relative w-full max-w-md rounded-3xl bg-white p-8 shadow-elevated"
          >
            <button
              type="button"
              onClick={onClose}
              aria-label="Close authentication modal"
              className="absolute top-4 right-4 rounded-full p-1.5 text-text-muted transition hover:bg-surface-cream hover:text-text-primary"
            >
              <X className="h-5 w-5" />
            </button>

            <div className="mb-6 flex flex-col items-center gap-1.5">
              <div className="flex items-center gap-2 text-2xl font-bold text-text-primary">
                <GraduationCap className="h-8 w-8 text-brand-primary" aria-hidden="true" />
                <span id="auth-modal-title">E-Tutor</span>
              </div>
              <p className="text-sm text-text-muted">
                {mode === "register"
                  ? "Create your learning or tutoring account"
                  : "Welcome back! Log in to continue"}
              </p>
            </div>

            {serverError && (
              <div
                role="alert"
                className="mb-4 rounded-xl border border-red-200 bg-accent-blush px-4 py-2.5 text-sm text-red-700"
              >
                {serverError}
              </div>
            )}

            {mode === "register" ? (
              <form
                onSubmit={registerForm.handleSubmit(handleRegister)}
                className="space-y-4"
                noValidate
              >
                <Input
                  id="reg-email"
                  type="email"
                  label="Email"
                  placeholder="Enter your email"
                  leftIcon={<Mail className="h-4 w-4" />}
                  error={registerForm.formState.errors.email?.message}
                  {...registerForm.register("email")}
                />
                <Input
                  id="reg-username"
                  type="text"
                  label="Username"
                  placeholder="Enter your Username"
                  leftIcon={<User className="h-4 w-4" />}
                  error={registerForm.formState.errors.username?.message}
                  {...registerForm.register("username")}
                />
                <Input
                  id="reg-password"
                  type="password"
                  label="Password"
                  placeholder="Enter your Password"
                  leftIcon={<Lock className="h-4 w-4" />}
                  error={registerForm.formState.errors.password?.message}
                  {...registerForm.register("password")}
                />

                <fieldset className="flex items-center gap-6 pt-1">
                  <legend className="sr-only">Account role</legend>
                  {(["STUDENT", "TUTOR"] as const).map((r) => (
                    <label
                      key={r}
                      className="flex cursor-pointer items-center gap-2 text-sm font-medium text-text-primary"
                    >
                      <input
                        type="radio"
                        value={r}
                        checked={selectedRole === r}
                        onChange={() => registerForm.setValue("role", r)}
                        className="h-4 w-4 accent-brand-primary"
                      />
                      {r === "STUDENT" ? "Student" : "Tutor"}
                    </label>
                  ))}
                </fieldset>

                <Button
                  type="submit"
                  size="lg"
                  className="w-full"
                  disabled={registerForm.formState.isSubmitting}
                >
                  {registerForm.formState.isSubmitting ? "Creating account..." : "Sign up"}
                </Button>

                <p className="text-center text-sm text-text-secondary">
                  Already have an account?{" "}
                  <button
                    type="button"
                    onClick={() => onSwitchMode("login")}
                    className="font-semibold text-brand-primary hover:underline"
                  >
                    Log in
                  </button>
                </p>
              </form>
            ) : (
              <form
                onSubmit={loginForm.handleSubmit(handleLogin)}
                className="space-y-4"
                noValidate
              >
                <Input
                  id="login-identifier"
                  type="text"
                  label="Email/Username"
                  placeholder="Enter your Email/Username"
                  leftIcon={<User className="h-4 w-4" />}
                  error={loginForm.formState.errors.identifier?.message}
                  {...loginForm.register("identifier")}
                />
                <Input
                  id="login-password"
                  type="password"
                  label="Password"
                  placeholder="Enter your Password"
                  leftIcon={<Lock className="h-4 w-4" />}
                  error={loginForm.formState.errors.password?.message}
                  {...loginForm.register("password")}
                />

                <p className="text-sm text-text-secondary">
                  Don&apos;t have an account?{" "}
                  <button
                    type="button"
                    onClick={() => onSwitchMode("register")}
                    className="font-semibold text-brand-primary hover:underline"
                  >
                    Sign up
                  </button>
                </p>

                <Button
                  type="submit"
                  size="lg"
                  className="w-full"
                  disabled={loginForm.formState.isSubmitting}
                >
                  {loginForm.formState.isSubmitting ? "Logging in..." : "Log in"}
                </Button>
              </form>
            )}
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );
}
