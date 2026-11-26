import { lazy, Suspense, useEffect, useState } from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import axios from "axios";
import { BrowserRouter, Route, Routes } from "react-router-dom";
import { ProtectedRoute } from "@/components/auth/ProtectedRoute";
import { Footer } from "@/components/layout/Footer";
import { Navbar } from "@/components/layout/Navbar";
import { PageSkeleton } from "@/components/ui/Skeleton";
import { useAuthStore } from "@/stores/authStore";
import type { AuthResponse } from "@/types/auth";

const AuthModal = lazy(() =>
  import("@/components/auth/AuthModal").then((m) => ({ default: m.AuthModal }))
);
const LandingPage = lazy(() => import("@/pages/LandingPage"));
const DashboardPage = lazy(() => import("@/pages/DashboardPage"));
const PlaceholderPage = lazy(() => import("@/pages/PlaceholderPage"));

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: 1,
    },
  },
});

const baseURL = import.meta.env.VITE_API_BASE_URL || "/api/v1";

function AppShell() {
  const [authModal, setAuthModal] = useState<{
    open: boolean;
    mode: "login" | "register";
    defaultRole: "STUDENT" | "TUTOR";
  }>({ open: false, mode: "login", defaultRole: "STUDENT" });

  const setSession = useAuthStore((s) => s.setSession);
  const clearSession = useAuthStore((s) => s.clearSession);

  useEffect(() => {
    let active = true;
    axios
      .post<AuthResponse>(`${baseURL}/auth/refresh`, null, { withCredentials: true })
      .then((res) => {
        if (active) setSession(res.data.accessToken, res.data.user);
      })
      .catch(() => {
        if (active) clearSession();
      });
    return () => {
      active = false;
    };
  }, [setSession, clearSession]);

  function openAuth(mode: "login" | "register", defaultRole: "STUDENT" | "TUTOR" = "STUDENT") {
    setAuthModal({ open: true, mode, defaultRole });
  }

  return (
    <div className="flex min-h-screen flex-col bg-white">
      <Navbar onOpenAuth={openAuth} />
      <main className="flex-1">
        <Suspense fallback={<PageSkeleton />}>
          <Routes>
            <Route path="/" element={<LandingPage />} />
            <Route
              path="/dashboard"
              element={
                <ProtectedRoute>
                  <DashboardPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/tutors"
              element={
                <PlaceholderPage
                  title="Find Tutors"
                  description="Tutor search, filters, and availability slots are coming in Phase 3."
                />
              }
            />
            <Route
              path="/chats"
              element={
                <ProtectedRoute>
                  <PlaceholderPage
                    title="Chats"
                    description="Real-time 1-to-1 messaging is coming in Phase 8."
                  />
                </ProtectedRoute>
              }
            />
            <Route
              path="/about"
              element={
                <PlaceholderPage
                  title="About E-Tutor"
                  description="Empowering students to learn anytime, anywhere."
                />
              }
            />
            <Route
              path="/refund-policy"
              element={
                <PlaceholderPage
                  title="Refund Policy"
                  description="At E-Tutor, we prioritize the satisfaction of our students and tutors."
                />
              }
            />
            <Route
              path="*"
              element={
                <PlaceholderPage
                  title="Page Not Found"
                  description="The page you requested does not exist."
                />
              }
            />
          </Routes>
        </Suspense>
      </main>
      <Footer />
      {authModal.open && (
        <Suspense fallback={null}>
          <AuthModal
            open={authModal.open}
            mode={authModal.mode}
            defaultRole={authModal.defaultRole}
            onClose={() => setAuthModal((s) => ({ ...s, open: false }))}
            onSwitchMode={(mode) => setAuthModal((s) => ({ ...s, mode }))}
          />
        </Suspense>
      )}
    </div>
  );
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <AppShell />
      </BrowserRouter>
    </QueryClientProvider>
  );
}
