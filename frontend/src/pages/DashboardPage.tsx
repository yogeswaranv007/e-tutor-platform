import { useQuery } from "@tanstack/react-query";
import { ShieldCheck, UserCheck } from "lucide-react";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/authStore";
import type { UserResponse } from "@/types/auth";
import { PageSkeleton } from "@/components/ui/Skeleton";

export default function DashboardPage() {
  const storeUser = useAuthStore((s) => s.user);

  const { data: me, isLoading } = useQuery({
    queryKey: ["users", "me"],
    queryFn: async () => {
      const res = await api.get<UserResponse>("/users/me");
      return res.data;
    },
    enabled: Boolean(storeUser),
  });

  if (isLoading) {
    return <PageSkeleton />;
  }

  const profile = me ?? storeUser;

  return (
    <div className="mx-auto max-w-5xl px-4 py-12 sm:px-6 lg:px-8">
      <div className="rounded-3xl bg-surface-cream p-8 shadow-card">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-brand-primary text-xl font-bold text-white">
              {profile?.username.slice(0, 1).toUpperCase()}
            </div>
            <div>
              <h1 className="text-2xl font-bold text-text-primary">
                {profile?.role === "TUTOR" ? "Tutor Dashboard" : "Student Dashboard"}
              </h1>
              <p className="text-sm text-text-secondary">{profile?.email}</p>
            </div>
          </div>

          <span className="inline-flex items-center gap-1.5 rounded-full bg-accent-green px-3.5 py-1 text-xs font-semibold text-emerald-900">
            <ShieldCheck className="h-4 w-4" aria-hidden="true" />
            Authenticated ({profile?.role})
          </span>
        </div>

        <div className="mt-8 grid gap-4 sm:grid-cols-2">
          <div className="rounded-2xl bg-white p-5 shadow-xs">
            <p className="text-xs font-medium uppercase tracking-wider text-text-muted">
              Username
            </p>
            <p className="mt-1 flex items-center gap-2 text-base font-semibold text-text-primary">
              <UserCheck className="h-4 w-4 text-brand-primary" aria-hidden="true" />
              {profile?.username}
            </p>
          </div>
          <div className="rounded-2xl bg-white p-5 shadow-xs">
            <p className="text-xs font-medium uppercase tracking-wider text-text-muted">
              Member Since
            </p>
            <p className="mt-1 text-base font-semibold text-text-primary">
              {profile?.createdAt ? new Date(profile.createdAt).toLocaleDateString() : "—"}
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
