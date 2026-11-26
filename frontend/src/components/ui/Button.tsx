import type { ButtonHTMLAttributes } from "react";
import { cn } from "@/lib/utils";

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: "primary" | "secondary" | "outline" | "ghost";
  size?: "sm" | "md" | "lg";
}

export function Button({
  className,
  variant = "primary",
  size = "md",
  ...props
}: ButtonProps) {
  return (
    <button
      className={cn(
        "inline-flex items-center justify-center gap-2 font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-primary disabled:pointer-events-none disabled:opacity-50",
        variant === "primary" &&
          "bg-brand-primary text-white hover:bg-brand-primary-hover",
        variant === "secondary" &&
          "bg-surface-cream text-text-primary hover:bg-surface-pill",
        variant === "outline" &&
          "border border-border-default bg-white text-text-primary hover:bg-surface-cream",
        variant === "ghost" &&
          "bg-transparent text-text-secondary hover:bg-surface-cream",
        size === "sm" && "rounded-lg px-3.5 py-1.5 text-sm",
        size === "md" && "rounded-lg px-5 py-2.5 text-sm",
        size === "lg" && "rounded-full px-6 py-3 text-base",
        className
      )}
      {...props}
    />
  );
}
