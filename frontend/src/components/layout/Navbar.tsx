import { useState } from "react";
import { GraduationCap, LogOut, Menu, User, X } from "lucide-react";
import { Link, NavLink, useNavigate } from "react-router-dom";
import { api } from "@/lib/api";
import { useAuthStore } from "@/stores/authStore";
import { Button } from "@/components/ui/Button";

interface NavbarProps {
  onOpenAuth: (mode: "login" | "register", defaultRole?: "STUDENT" | "TUTOR") => void;
}

export function Navbar({ onOpenAuth }: NavbarProps) {
  const [mobileOpen, setMobileOpen] = useState(false);
  const { user, clearSession } = useAuthStore();
  const navigate = useNavigate();

  async function handleLogout() {
    try {
      await api.post("/auth/logout");
    } finally {
      clearSession();
      setMobileOpen(false);
      navigate("/");
    }
  }

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    `text-sm font-medium transition-colors ${
      isActive ? "text-brand-primary" : "text-white/90 hover:text-brand-primary"
    }`;

  return (
    <header className="sticky top-0 z-40 h-[70px] bg-navy-900 text-white shadow-sm">
      <div className="mx-auto flex h-full max-w-7xl items-center justify-between px-4 sm:px-6 lg:px-8">
        <Link to="/" className="flex items-center gap-2.5 text-xl font-bold tracking-tight">
          <GraduationCap className="h-7 w-7 text-brand-primary" aria-hidden="true" />
          <span>E-Tutor</span>
        </Link>

        <nav className="hidden items-center gap-7 md:flex" aria-label="Main navigation">
          <NavLink to="/dashboard" className={navLinkClass}>
            Dashboard
          </NavLink>
          <NavLink to="/tutors" className={navLinkClass}>
            Find Tutors
          </NavLink>
          {(!user || user.role === "STUDENT") && (
            <button
              type="button"
              onClick={() => onOpenAuth("register", "TUTOR")}
              className="text-sm font-medium text-white/90 transition-colors hover:text-brand-primary"
            >
              Become a Tutor
            </button>
          )}
          <NavLink to="/chats" className={navLinkClass}>
            Chats
          </NavLink>
          <NavLink to="/about" className={navLinkClass}>
            About
          </NavLink>
        </nav>

        <div className="hidden items-center gap-3 md:flex">
          {user ? (
            <>
              <Link
                to="/dashboard"
                className="flex items-center gap-2 rounded-lg bg-white/10 px-3 py-1.5 text-sm font-medium text-white transition hover:bg-white/20"
              >
                <User className="h-4 w-4 text-brand-primary" aria-hidden="true" />
                <span>{user.username}</span>
                <span className="rounded bg-brand-primary/20 px-1.5 py-0.5 text-[11px] font-semibold text-brand-primary">
                  {user.role}
                </span>
              </Link>
              <Button
                variant="primary"
                size="sm"
                onClick={handleLogout}
                aria-label="Log out"
              >
                <LogOut className="h-4 w-4" aria-hidden="true" />
                Log out
              </Button>
            </>
          ) : (
            <>
              <Button
                variant="secondary"
                size="sm"
                onClick={() => onOpenAuth("register")}
              >
                Sign up
              </Button>
              <Button
                variant="primary"
                size="sm"
                onClick={() => onOpenAuth("login")}
              >
                Log in
              </Button>
            </>
          )}
        </div>

        <button
          type="button"
          className="rounded-lg p-2 text-white hover:bg-white/10 md:hidden"
          onClick={() => setMobileOpen((v) => !v)}
          aria-label={mobileOpen ? "Close menu" : "Open menu"}
          aria-expanded={mobileOpen}
        >
          {mobileOpen ? <X className="h-6 w-6" /> : <Menu className="h-6 w-6" />}
        </button>
      </div>

      {mobileOpen && (
        <div className="border-t border-white/10 bg-navy-900 px-4 py-4 md:hidden">
          <nav className="flex flex-col gap-3" aria-label="Mobile navigation">
            <NavLink
              to="/dashboard"
              className={navLinkClass}
              onClick={() => setMobileOpen(false)}
            >
              Dashboard
            </NavLink>
            <NavLink
              to="/tutors"
              className={navLinkClass}
              onClick={() => setMobileOpen(false)}
            >
              Find Tutors
            </NavLink>
            <NavLink
              to="/chats"
              className={navLinkClass}
              onClick={() => setMobileOpen(false)}
            >
              Chats
            </NavLink>
            <NavLink
              to="/about"
              className={navLinkClass}
              onClick={() => setMobileOpen(false)}
            >
              About
            </NavLink>
            <div className="mt-2 flex gap-2 border-t border-white/10 pt-3">
              {user ? (
                <Button variant="primary" size="sm" className="w-full" onClick={handleLogout}>
                  Log out ({user.username})
                </Button>
              ) : (
                <>
                  <Button
                    variant="secondary"
                    size="sm"
                    className="flex-1"
                    onClick={() => {
                      setMobileOpen(false);
                      onOpenAuth("register");
                    }}
                  >
                    Sign up
                  </Button>
                  <Button
                    variant="primary"
                    size="sm"
                    className="flex-1"
                    onClick={() => {
                      setMobileOpen(false);
                      onOpenAuth("login");
                    }}
                  >
                    Log in
                  </Button>
                </>
              )}
            </div>
          </nav>
        </div>
      )}
    </header>
  );
}
