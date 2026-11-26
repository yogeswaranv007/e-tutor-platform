import { useState, type FormEvent } from "react";
import {
  ArrowRight,
  Award,
  BookOpen,
  Briefcase,
  CalendarCheck,
  Camera,
  Check,
  CheckCircle2,
  Code2,
  DollarSign,
  Flame,
  HeartPulse,
  Megaphone,
  Palette,
  Search,
  Sparkles,
  TrendingUp,
  UserCheck,
  Video,
} from "lucide-react";
import { useNavigate } from "react-router-dom";
import { Button } from "@/components/ui/Button";
import { cn } from "@/lib/utils";

const MOST_SEARCHED = ["Algebra", "Calculus", "CSS", "Java", "Python", "JavaScript", "HTML"];

interface SampleChallenge {
  subject: string;
  tutorName: string;
  question: string;
  options: string[];
  correctIndex: number;
  hint: string;
}

const SAMPLE_CHALLENGES: SampleChallenge[] = [
  {
    subject: "Algebra",
    tutorName: "Priya S.",
    question: "Solve for x: 3x + 7 = 22",
    options: ["x = 3", "x = 5", "x = 7", "x = 15"],
    correctIndex: 1,
    hint: "Subtract 7 from both sides -> 3x = 15, then divide by 3.",
  },
  {
    subject: "Python",
    tutorName: "Arjun M.",
    question: "What does len([10, 20, 30][1:]) return?",
    options: ["1", "2", "3", "Error"],
    correctIndex: 1,
    hint: "Slicing [1:] skips index 0 and keeps [20, 30].",
  },
  {
    subject: "Calculus",
    tutorName: "Elena R.",
    question: "What is the derivative of f(x) = x^3?",
    options: ["x^2", "3x", "3x^2", "x^3 / 3"],
    correctIndex: 2,
    hint: "Use the power rule: d/dx (x^n) = n * x^(n - 1).",
  },
];

type AudienceTab = "STUDENT" | "TUTOR" | "PARENT";

const AUDIENCE_STEPS: Record<
  AudienceTab,
  {
    subtitle: string;
    steps: { icon: typeof UserCheck; title: string; description: string }[];
  }
> = {
  STUDENT: {
    subtitle: "Master tough subjects with 1-on-1 live guidance and interactive practice.",
    steps: [
      {
        icon: UserCheck,
        title: "Choose Your Tutor",
        description:
          "Filter verified tutors by subject, language, experience, and hourly rate to find your ideal match.",
      },
      {
        icon: CalendarCheck,
        title: "Book Your Session",
        description:
          "Pick an open time slot that fits your schedule and lock it in with instant confirmation.",
      },
      {
        icon: BookOpen,
        title: "Learn & Track Progress",
        description:
          "Join HD 1-on-1 video rooms, submit assignments, chat with your tutor, and build study streaks.",
      },
    ],
  },
  TUTOR: {
    subtitle: "Turn your expertise into flexible income with built-in scheduling and classroom tools.",
    steps: [
      {
        icon: Sparkles,
        title: "Build Your Profile",
        description:
          "Showcase your subjects, teaching experience, languages, and hourly rate in minutes.",
      },
      {
        icon: CalendarCheck,
        title: "Set Your Availability",
        description:
          "Publish open 1-hour slots on your calendar and accept bookings without double-booking.",
      },
      {
        icon: DollarSign,
        title: "Teach, Grade & Earn",
        description:
          "Host live video sessions, assign practice work, grade submissions, and track your earnings.",
      },
    ],
  },
  PARENT: {
    subtitle: "Full visibility into your child's upcoming sessions, assignments, and tutor feedback.",
    steps: [
      {
        icon: UserCheck,
        title: "Vetted Educators",
        description:
          "Browse transparent tutor profiles, verified experience, and real post-session student reviews.",
      },
      {
        icon: Video,
        title: "Structured Live Sessions",
        description:
          "Every session has a dedicated private room, clear agenda, and automated email reminders.",
      },
      {
        icon: Award,
        title: "Measurable Growth",
        description:
          "Follow completed assignments, tutor feedback, and subscription usage from one dashboard.",
      },
    ],
  },
};

const CATEGORIES = [
  { label: "Business", icon: Briefcase, bg: "bg-accent-lavender", count: "24 Tutors" },
  { label: "IT and Software", icon: Code2, bg: "bg-accent-green", count: "68 Tutors" },
  { label: "Finance And Accounting", icon: DollarSign, bg: "bg-brand-tint", count: "19 Tutors" },
  { label: "Personal Development", icon: Sparkles, bg: "bg-brand-tint", count: "31 Tutors" },
  { label: "Photography and Video", icon: Camera, bg: "bg-surface-muted", count: "14 Tutors" },
  { label: "Design", icon: Palette, bg: "bg-accent-blush", count: "27 Tutors" },
  { label: "Health and Fitness", icon: HeartPulse, bg: "bg-accent-green", count: "16 Tutors" },
  { label: "Marketing", icon: Megaphone, bg: "bg-accent-lavender", count: "22 Tutors" },
];

const PLANS = [
  {
    name: "Basic Plan",
    monthlyPrice: 499,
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
    monthlyPrice: 1499,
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
    monthlyPrice: 2999,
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
  const [challengeIdx, setChallengeIdx] = useState(0);
  const [selectedOption, setSelectedOption] = useState<number | null>(null);
  const [streak, setStreak] = useState(3);
  const [audience, setAudience] = useState<AudienceTab>("STUDENT");
  const [billing, setBilling] = useState<"monthly" | "quarterly">("monthly");
  const navigate = useNavigate();

  const challenge = SAMPLE_CHALLENGES[challengeIdx];
  const isCorrect = selectedOption === challenge.correctIndex;

  function handleSearch(e: FormEvent) {
    e.preventDefault();
    const trimmed = query.trim();
    navigate(trimmed ? `/tutors?q=${encodeURIComponent(trimmed)}` : "/tutors");
  }

  function handleSelectChallenge(idx: number) {
    setChallengeIdx(idx);
    setSelectedOption(null);
  }

  function handleAnswer(optionIdx: number) {
    if (selectedOption === null && optionIdx === challenge.correctIndex) {
      setStreak((s) => s + 1);
    }
    setSelectedOption(optionIdx);
  }

  return (
    <div>
      {/* Hero Section */}
      <section className="bg-surface-cream px-4 py-12 sm:px-6 lg:px-8 lg:py-16">
        <div className="mx-auto max-w-6xl">
          <div className="grid items-center gap-10 lg:grid-cols-12">
            <div className="text-center lg:col-span-6 lg:text-left">
              <span className="inline-flex items-center gap-1.5 rounded-full bg-brand-tint px-3.5 py-1 text-xs font-semibold text-brand-primary">
                <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
                Live 1-on-1 Interactive Learning
              </span>
              <h1 className="mt-4 text-4xl font-bold tracking-tight text-text-primary sm:text-5xl lg:text-[56px] lg:leading-[1.12]">
                Connect with Expert Tutors Anytime, Anywhere!
              </h1>
              <p className="mt-4 text-base text-text-secondary sm:text-lg">
                Practice concepts live, solve challenges step by step, and track every milestone
                with a dedicated mentor.
              </p>

              {/* Search Bar */}
              <form
                onSubmit={handleSearch}
                className="mt-7 flex overflow-hidden rounded-full border border-border-default bg-white shadow-card"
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
              <div className="mt-5 flex flex-wrap items-center justify-center gap-2 text-xs sm:text-sm lg:justify-start">
                <span className="inline-flex items-center gap-1.5 font-semibold text-text-primary">
                  <TrendingUp className="h-4 w-4 text-text-secondary" aria-hidden="true" />
                  Most searched :
                </span>
                {MOST_SEARCHED.map((tag) => (
                  <button
                    key={tag}
                    type="button"
                    onClick={() => navigate(`/tutors?q=${encodeURIComponent(tag)}`)}
                    className="rounded-md bg-surface-pill px-3 py-1 text-text-secondary transition hover:bg-brand-primary hover:text-white"
                  >
                    {tag}
                  </button>
                ))}
              </div>
            </div>

            {/* Prodigy-Inspired Interactive Mini-Challenge Card */}
            <div className="flex justify-center lg:col-span-6">
              <div className="w-full max-w-lg rounded-3xl bg-navy-900 p-6 text-white shadow-elevated">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex gap-1.5" role="tablist" aria-label="Sample subject">
                    {SAMPLE_CHALLENGES.map((item, idx) => (
                      <button
                        key={item.subject}
                        type="button"
                        role="tab"
                        aria-selected={challengeIdx === idx}
                        onClick={() => handleSelectChallenge(idx)}
                        className={cn(
                          "rounded-full px-3 py-1 text-xs font-semibold transition",
                          challengeIdx === idx
                            ? "bg-brand-primary text-white"
                            : "bg-white/10 text-white/80 hover:bg-white/20"
                        )}
                      >
                        {item.subject}
                      </button>
                    ))}
                  </div>
                  <span className="inline-flex items-center gap-1 rounded-full bg-white/10 px-2.5 py-1 text-xs font-semibold text-accent-gold">
                    <Flame className="h-3.5 w-3.5" aria-hidden="true" />
                    {streak} Streak
                  </span>
                </div>

                <div className="mt-5 rounded-2xl bg-white/10 p-5">
                  <p className="text-xs text-white/70">
                    Live Warm-up with <strong className="text-white">{challenge.tutorName}</strong>
                  </p>
                  <p className="mt-1.5 text-lg font-semibold">{challenge.question}</p>

                  <div className="mt-4 grid grid-cols-2 gap-2.5">
                    {challenge.options.map((opt, idx) => {
                      const chosen = selectedOption === idx;
                      const right = idx === challenge.correctIndex;
                      return (
                        <button
                          key={opt}
                          type="button"
                          onClick={() => handleAnswer(idx)}
                          className={cn(
                            "rounded-xl border px-3.5 py-2.5 text-left text-sm font-medium transition",
                            selectedOption === null &&
                              "border-white/20 bg-white/5 hover:border-brand-primary hover:bg-white/15",
                            selectedOption !== null &&
                              right &&
                              "border-emerald-400 bg-emerald-500/20 text-emerald-200",
                            selectedOption !== null &&
                              chosen &&
                              !right &&
                              "border-red-400 bg-red-500/20 text-red-200",
                            selectedOption !== null &&
                              !chosen &&
                              !right &&
                              "border-white/10 bg-white/5 opacity-60"
                          )}
                        >
                          {opt}
                        </button>
                      );
                    })}
                  </div>

                  {selectedOption !== null && (
                    <div
                      className={cn(
                        "mt-4 flex items-start gap-2 rounded-xl px-3.5 py-2.5 text-xs",
                        isCorrect
                          ? "bg-emerald-500/20 text-emerald-100"
                          : "bg-amber-500/20 text-amber-100"
                      )}
                    >
                      <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
                      <div>
                        <p className="font-semibold">
                          {isCorrect ? "Nice! +1 Streak" : "Almost there — here is a tutor hint:"}
                        </p>
                        <p className="mt-0.5 opacity-90">{challenge.hint}</p>
                      </div>
                    </div>
                  )}
                </div>

                <div className="mt-4 flex items-center justify-between text-xs text-white/75">
                  <span>Want a live walkthrough?</span>
                  <button
                    type="button"
                    onClick={() => navigate(`/tutors?q=${encodeURIComponent(challenge.subject)}`)}
                    className="inline-flex items-center gap-1 font-semibold text-brand-primary hover:underline"
                  >
                    Find {challenge.subject} Tutors
                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Major Steps To Follow + Role Switcher */}
      <section className="bg-white px-4 py-16 sm:px-6 lg:px-8">
        <div className="mx-auto max-w-6xl">
          <h2 className="text-center text-3xl font-bold text-text-primary sm:text-4xl">
            Major <span className="text-brand-primary">Steps</span> To Follow
          </h2>
          <p className="mx-auto mt-3 max-w-2xl text-center text-sm text-text-secondary sm:text-base">
            {AUDIENCE_STEPS[audience].subtitle}
          </p>

          <div
            className="mx-auto mt-7 flex w-fit rounded-full bg-surface-cream p-1.5"
            role="tablist"
            aria-label="Choose your role"
          >
            {(
              [
                { key: "STUDENT", label: "For Students" },
                { key: "TUTOR", label: "For Tutors" },
                { key: "PARENT", label: "For Parents" },
              ] as const
            ).map((tab) => (
              <button
                key={tab.key}
                type="button"
                role="tab"
                aria-selected={audience === tab.key}
                onClick={() => setAudience(tab.key)}
                className={cn(
                  "rounded-full px-5 py-2 text-xs font-semibold transition sm:text-sm",
                  audience === tab.key
                    ? "bg-brand-primary text-white shadow-xs"
                    : "text-text-secondary hover:text-text-primary"
                )}
              >
                {tab.label}
              </button>
            ))}
          </div>

          <div className="mt-10 grid gap-8 md:grid-cols-3">
            {AUDIENCE_STEPS[audience].steps.map(({ icon: Icon, title, description }, idx) => (
              <article
                key={title}
                className="group rounded-2xl border border-border-default/60 bg-white p-8 text-center shadow-card transition duration-200 hover:-translate-y-1.5 hover:border-brand-primary/40 hover:shadow-elevated"
              >
                <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-2xl bg-brand-tint text-brand-primary transition group-hover:scale-105 group-hover:bg-brand-primary group-hover:text-white">
                  <Icon className="h-8 w-8" aria-hidden="true" />
                </div>
                <span className="mt-5 inline-block text-xs font-bold tracking-wider text-brand-primary uppercase">
                  Step 0{idx + 1}
                </span>
                <h3 className="mt-1 text-lg font-bold text-text-primary">{title}</h3>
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
            {CATEGORIES.map(({ label, icon: Icon, bg, count }) => (
              <button
                key={label}
                type="button"
                onClick={() => navigate(`/tutors?q=${encodeURIComponent(label)}`)}
                className={`group flex items-center justify-between gap-4 rounded-xl ${bg} px-5 py-4 text-left shadow-xs transition duration-200 hover:-translate-y-1 hover:shadow-card`}
              >
                <div className="flex items-center gap-4">
                  <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg bg-white/85 text-text-primary transition group-hover:scale-105">
                    <Icon className="h-5 w-5" aria-hidden="true" />
                  </span>
                  <div>
                    <span className="block text-sm font-semibold text-text-primary">{label}</span>
                    <span className="text-xs text-text-muted">{count}</span>
                  </div>
                </div>
                <ArrowRight
                  className="h-4 w-4 text-text-muted transition group-hover:translate-x-1 group-hover:text-brand-primary"
                  aria-hidden="true"
                />
              </button>
            ))}
          </div>
        </div>
      </section>

      {/* Pricing Plans */}
      <section id="pricing" className="bg-white px-4 py-16 sm:px-6 lg:px-8">
        <div className="mx-auto max-w-5xl">
          <div className="flex flex-col items-center text-center">
            <h2 className="text-3xl font-bold text-text-primary sm:text-4xl">
              Flexible Learning Plans
            </h2>
            <div className="mt-5 inline-flex items-center gap-1 rounded-full bg-surface-cream p-1.5">
              <button
                type="button"
                onClick={() => setBilling("monthly")}
                className={cn(
                  "rounded-full px-4 py-1.5 text-xs font-semibold transition sm:text-sm",
                  billing === "monthly"
                    ? "bg-navy-900 text-white"
                    : "text-text-secondary hover:text-text-primary"
                )}
              >
                Monthly
              </button>
              <button
                type="button"
                onClick={() => setBilling("quarterly")}
                className={cn(
                  "rounded-full px-4 py-1.5 text-xs font-semibold transition sm:text-sm",
                  billing === "quarterly"
                    ? "bg-navy-900 text-white"
                    : "text-text-secondary hover:text-text-primary"
                )}
              >
                Quarterly <span className="text-brand-primary">(-20%)</span>
              </button>
            </div>
          </div>

          <div className="mt-12 grid items-center gap-6 md:grid-cols-3">
            {PLANS.map((plan) => {
              const displayPrice =
                billing === "quarterly"
                  ? Math.round(plan.monthlyPrice * 0.8)
                  : plan.monthlyPrice;
              return (
                <article
                  key={plan.name}
                  className={
                    plan.featured
                      ? "rounded-2xl bg-brand-primary p-8 text-white shadow-elevated transition hover:-translate-y-1 md:-my-4 md:py-12"
                      : "rounded-2xl border border-border-default bg-white p-8 text-text-primary shadow-card transition hover:-translate-y-1"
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
                    &#8377;{displayPrice}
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
              );
            })}
          </div>
        </div>
      </section>
    </div>
  );
}
