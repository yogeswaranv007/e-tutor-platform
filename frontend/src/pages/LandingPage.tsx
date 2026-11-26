import { useState, type FormEvent } from "react";
import {
  BookOpen,
  Briefcase,
  CalendarCheck,
  Camera,
  Check,
  Code2,
  DollarSign,
  HeartPulse,
  Megaphone,
  Palette,
  Search,
  Sparkles,
  TrendingUp,
  UserCheck,
} from "lucide-react";
import { useNavigate } from "react-router-dom";
import { Button } from "@/components/ui/Button";

const MOST_SEARCHED = ["Algebra", "Calculus", "CSS", "Java", "Python", "JavaScript", "HTML"];

const STEPS = [
  {
    icon: UserCheck,
    title: "Choose Your Tutor",
    description:
      "Browse through expert tutors in various subjects and select the one that fits your learning style and needs.",
  },
  {
    icon: CalendarCheck,
    title: "Book Your Session",
    description:
      "Easily schedule one-on-one live tutoring sessions at a time that works for you with just a few clicks.",
  },
  {
    icon: BookOpen,
    title: "Learn And Track Assignment",
    description:
      "Engage in interactive learning and keep track of your assignments, deadlines, and progress all in one place.",
  },
];

const CATEGORIES = [
  { label: "Business", icon: Briefcase, bg: "bg-accent-lavender" },
  { label: "IT and Software", icon: Code2, bg: "bg-accent-green" },
  { label: "Finance And Accounting", icon: DollarSign, bg: "bg-brand-tint" },
  { label: "Personal Development", icon: Sparkles, bg: "bg-brand-tint" },
  { label: "Photography and Video", icon: Camera, bg: "bg-surface-muted" },
  { label: "Design", icon: Palette, bg: "bg-accent-blush" },
  { label: "Health and Fitness", icon: HeartPulse, bg: "bg-accent-green" },
  { label: "Marketing", icon: Megaphone, bg: "bg-accent-lavender" },
];

const PLANS = [
  {
    name: "Basic Plan",
    price: "499",
    featured: false,
    features: [
      "Limited Tutoring Sessions.",
      "Limited Scheduling Flexibility.",
      "Basic Tutor Search.",
      "Limited Files Upload.",
    ],
  },
  {
    name: "Standard Plan",
    price: "1499",
    featured: true,
    features: [
      "Increased Tutoring Sessions",
      "Priority Booking",
      "Full Learning Resources",
      "Assignment Tracking",
      "Advanced Search Filters",
    ],
  },
  {
    name: "Premium Plan",
    price: "2999",
    featured: false,
    features: [
      "Unlimited Tutoring Sessions",
      "Flexible Scheduling",
      "One-on-One Mentorship",
      "Family Plan Options",
    ],
  },
];

export default function LandingPage() {
  const [query, setQuery] = useState("");
  const navigate = useNavigate();

  function handleSearch(e: FormEvent) {
    e.preventDefault();
    const trimmed = query.trim();
    navigate(trimmed ? `/tutors?q=${encodeURIComponent(trimmed)}` : "/tutors");
  }

  return (
    <div>
      {/* Hero Section */}
      <section className="bg-surface-cream px-4 py-14 sm:px-6 lg:px-8 lg:py-20">
        <div className="mx-auto max-w-6xl">
          <div className="grid items-center gap-10 lg:grid-cols-12">
            <div className="text-center lg:col-span-7 lg:text-left">
              <h1 className="text-4xl font-bold tracking-tight text-text-primary sm:text-5xl lg:text-6xl lg:leading-[1.15]">
                Connect with Expert Tutors Anytime, Anywhere!
              </h1>
            </div>

            <div className="flex justify-center lg:col-span-5">
              <div className="relative w-full max-w-md overflow-hidden rounded-3xl bg-navy-900 p-6 text-white shadow-elevated">
                <div className="flex items-center justify-between text-xs text-white/70">
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-brand-primary" />
                    Live 1-on-1 Session
                  </span>
                  <span>HD Video + Whiteboard</span>
                </div>
                <div className="mt-5 grid grid-cols-2 gap-3">
                  <div className="rounded-2xl bg-white/10 p-4">
                    <div className="h-10 w-10 rounded-full bg-brand-primary/25 text-center leading-10 font-bold text-brand-primary">
                      T
                    </div>
                    <p className="mt-3 text-sm font-semibold">Verified Tutor</p>
                    <p className="text-xs text-white/70">Algebra &amp; Calculus</p>
                  </div>
                  <div className="rounded-2xl bg-white/10 p-4">
                    <div className="h-10 w-10 rounded-full bg-accent-blue/25 text-center leading-10 font-bold text-accent-blue">
                      S
                    </div>
                    <p className="mt-3 text-sm font-semibold">Interactive Lab</p>
                    <p className="text-xs text-white/70">Real-time Q&amp;A</p>
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* Search Bar */}
          <form
            onSubmit={handleSearch}
            className="mx-auto mt-10 flex max-w-2xl overflow-hidden rounded-full border border-border-default bg-white shadow-card"
          >
            <label htmlFor="hero-search" className="sr-only">
              What would you like to learn?
            </label>
            <input
              id="hero-search"
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="What would you like to learn?"
              className="flex-1 bg-transparent px-6 py-3.5 text-sm text-text-primary placeholder:text-text-subtle focus:outline-none sm:text-base"
            />
            <button
              type="submit"
              aria-label="Search tutors"
              className="flex items-center justify-center bg-brand-primary px-7 text-white transition hover:bg-brand-primary-hover"
            >
              <Search className="h-5 w-5" />
            </button>
          </form>

          {/* Most Searched Pills */}
          <div className="mx-auto mt-6 flex max-w-2xl flex-wrap items-center justify-center gap-2.5 text-xs sm:text-sm">
            <span className="inline-flex items-center gap-1.5 font-semibold text-text-primary">
              <TrendingUp className="h-4 w-4 text-text-secondary" aria-hidden="true" />
              Most searched :
            </span>
            {MOST_SEARCHED.map((tag) => (
              <button
                key={tag}
                type="button"
                onClick={() => navigate(`/tutors?q=${encodeURIComponent(tag)}`)}
                className="rounded-md bg-surface-pill px-3.5 py-1 text-text-secondary transition hover:bg-brand-primary hover:text-white"
              >
                {tag}
              </button>
            ))}
          </div>
        </div>
      </section>

      {/* Major Steps To Follow */}
      <section className="bg-white px-4 py-16 sm:px-6 lg:px-8">
        <div className="mx-auto max-w-6xl">
          <h2 className="text-center text-3xl font-bold text-text-primary sm:text-4xl">
            Major <span className="text-brand-primary">Steps</span> To Follow
          </h2>
          <div className="mt-12 grid gap-8 md:grid-cols-3">
            {STEPS.map(({ icon: Icon, title, description }) => (
              <article
                key={title}
                className="rounded-2xl border border-border-default/60 bg-white p-8 text-center shadow-card transition hover:-translate-y-1"
              >
                <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-2xl bg-brand-tint text-brand-primary">
                  <Icon className="h-8 w-8" aria-hidden="true" />
                </div>
                <h3 className="mt-6 text-lg font-bold text-text-primary">{title}</h3>
                <p className="mt-3 text-sm leading-relaxed text-text-secondary">
                  {description}
                </p>
              </article>
            ))}
          </div>
        </div>
      </section>

      {/* Popular Categories */}
      <section className="bg-surface-cream px-4 py-16 sm:px-6 lg:px-8">
        <div className="mx-auto max-w-5xl">
          <h2 className="text-center text-3xl font-bold text-text-primary sm:text-4xl">
            Popular Categories
          </h2>
          <div className="mt-10 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {CATEGORIES.map(({ label, icon: Icon, bg }) => (
              <button
                key={label}
                type="button"
                onClick={() => navigate(`/tutors?q=${encodeURIComponent(label)}`)}
                className={`flex items-center gap-4 rounded-xl ${bg} px-5 py-4 text-left shadow-xs transition hover:-translate-y-0.5 hover:shadow-card`}
              >
                <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg bg-white/80 text-text-primary">
                  <Icon className="h-5 w-5" aria-hidden="true" />
                </span>
                <span className="text-sm font-medium text-text-primary">{label}</span>
              </button>
            ))}
          </div>
        </div>
      </section>

      {/* Pricing Plans */}
      <section id="pricing" className="bg-white px-4 py-16 sm:px-6 lg:px-8">
        <div className="mx-auto max-w-5xl">
          <div className="grid items-center gap-6 md:grid-cols-3">
            {PLANS.map((plan) => (
              <article
                key={plan.name}
                className={
                  plan.featured
                    ? "rounded-2xl bg-brand-primary p-8 text-white shadow-elevated md:-my-4 md:py-12"
                    : "rounded-2xl border border-border-default bg-white p-8 text-text-primary shadow-card"
                }
              >
                <h3
                  className={
                    plan.featured
                      ? "text-center text-lg font-medium text-white"
                      : "text-center text-lg font-medium text-brand-primary"
                  }
                >
                  {plan.name}
                </h3>
                <p className="mt-4 text-center text-4xl font-bold">
                  &#8377;{plan.price}
                  <span className="text-base font-normal opacity-80">/month</span>
                </p>

                <ul className="mt-7 space-y-3 text-sm">
                  {plan.features.map((feat) => (
                    <li key={feat} className="flex items-start gap-2.5">
                      <Check className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                      <span>{feat}</span>
                    </li>
                  ))}
                </ul>

                <div className="mt-8">
                  <Button
                    variant={plan.featured ? "secondary" : "primary"}
                    className="w-full"
                    onClick={() => navigate("/tutors")}
                  >
                    Start Learning
                  </Button>
                </div>
              </article>
            ))}
          </div>
        </div>
      </section>
    </div>
  );
}
