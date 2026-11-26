# E-Tutor Design Screens Inventory & Route Mapping

## 1. Files in `design/`

| File | Type / Size | Dimensions | Role in Design |
|---|---|---|---|
| `Subscription based Live one-on-one tutoring web.pdf` | PDF (84.8 MB) | `37851 × 20483 pt` (1 Figma canvas) | Complete Figma board containing **43 top-level 1440px screens** |
| `Rectangle 120.png` | PNG (8.0 KB) | `1440 × 1015` | Background / overlay rectangle |
| `image.svg` | SVG (669 KB) | Vector | Subtle background doodle/pattern / illustration |
| `image-1.png` | PNG (35.2 KB) | `151 × 150` | Illustration / icon asset |
| `image-2.png` | PNG (5.0 KB) | `50 × 50` | Small UI icon / avatar |
| `image-3.png` | PNG (4.7 KB) | `50 × 50` | Small UI icon / avatar |
| `image-4.png` | PNG (5.0 KB) | `50 × 50` | Small UI icon / avatar |
| `image-5.png` | PNG (4.7 KB) | `50 × 50` | Small UI icon / avatar |
| `image.png` | PNG (4.7 KB) | `48 × 47` | Small UI icon |
| `image 43.png` | PNG (1.6 KB) | `42 × 45` | Small UI icon |
| `image.jpg` | JPG (4.3 KB) | `50 × 50` | Small avatar thumbnail |
| `image-1.jpg` | JPG (4.3 KB) | `50 × 50` | Small avatar thumbnail |

> **Note:** No full-size per-screen PNGs exist in `design/` besides `Rectangle 120.png`; all 43 screens live on the single giant Figma canvas in `Subscription based Live one-on-one tutoring web.pdf`. We extracted all 43 screens (`screen_01`–`screen_43`) from the PDF for pixel-level reference. Original `design/` exports are **not** copied into `frontend/public/`.

---

## 2. Screen-to-Route Mapping (43 PDF Frames)

| PDF Frame | Screen Summary | Planned Route | Page Component | Role | Backend Phase | Notes / Flags |
|---|---|---|---|---|---|---|
| `screen_05` | Landing Page (logged out): Hero search, Steps, Categories, 3 Pricing plans, Footer | `/` | `LandingPage` | Public | Phase 0/1/3/9/10 | Primary public home (`h=3861`) |
| `screen_10` | Landing Page (logged in as Student) | `/` | `LandingPage` | Student | Phase 1/3/9/10 | Shows user name + `Log out` in navbar |
| `screen_29` | Landing Page (logged in as Tutor) | `/` | `LandingPage` | Tutor | Phase 1/3/9/10 | Tutor variant of home |
| `screen_06`, `screen_07`, `screen_25` | Sign Up Modal (Email, Username, Password, Student/Tutor radio, Google OAuth) | `/register` (or modal on `/`) | `RegisterModal` / `RegisterPage` | Public | Phase 1 | `06`/`07` toggle Student/Tutor; `25` is a duplicate. Label says "Sign in" in Figma; we will label clearly as **Sign up**. Google OAuth is **deferred/optional** unless OAuth credentials are configured. |
| `screen_08`, `screen_09`, `screen_26` | Log In Modal (Email/Username, Password, Student/Tutor radio, Google OAuth) | `/login` (or modal on `/`) | `LoginModal` / `LoginPage` | Public | Phase 1 | `08`/`09` toggle Student/Tutor; `26` is a duplicate. |
| `screen_11`, `screen_30`, `screen_31` | About Page ("Empowering Students to Learn Anytime, Anywhere", Why E-Tutor, FAQ) | `/about` | `AboutPage` | Public / Auth | Phase 10 | `11` (Student), `30` (Public), `31` (Tutor) — same content with navbar auth state |
| `screen_28` | Refund Policy Page | `/refund-policy` | `RefundPolicyPage` | Public | Phase 10 | Linked from footer/checkout |
| `screen_12` | Student Profile (Name, Gender, Location, Edit) | `/profile` | `ProfilePage` | Student | Phase 2 | Inline edit + avatar upload |
| `screen_32` | Tutor Profile (Name, Gender, Location, Specialization, Rate, Bio, Edit) | `/profile` | `ProfilePage` | Tutor | Phase 2 | Tutor-specific fields |
| `screen_15` | Find Tutors (Search bar, Today/Tomorrow/This week, Language, Subject, Price, Experience filters, Tutor cards) | `/tutors` | `FindTutorsPage` | Public / Student | Phase 3 | Keyset-paginated tutor search |
| `screen_16` | Tutor Detail & Today's Available Sessions (`09:00-10:00`, etc.) | `/tutors/:tutorId` | `TutorDetailPage` | Public / Student | Phase 3 | Shows bio, subjects, reviews, available slots |
| `screen_39` | Tutor Public/Confirmed Sessions Preview | `/tutors/:tutorId` | `TutorDetailPage` | Tutor / Student | Phase 3 | Shows specialization, experience, confirmed sessions |
| `screen_02`, `screen_03`, `screen_17` | Book Your Session (Tutor, Lesson, Rate, Date calendar, Time slot) | `/book/:tutorId` | `BookSessionPage` | Student | Phase 4 | `02`/`03`/`17` show date selection states |
| `screen_18` | Session Checkout / Payment Information | `/checkout/:bookingId` | `CheckoutPage` | Student | Phase 5 | Figma shows raw card inputs; we will use **Razorpay Checkout** (no raw card fields stored on our server) |
| `screen_19` | Subscription Checkout / Payment | `/subscriptions/checkout/:planId` | `SubscriptionCheckoutPage` | Student | Phase 5 / 9 | Uses Razorpay Checkout |
| `screen_01`, `screen_04`, `screen_20`, `screen_27` | Student Plan Details + Scheduled Lessons | `/dashboard` (or `/subscription`) | `StudentDashboardPage` | Student | Phase 6 / 9 | `01`, `04`, `20`, `27` are near-identical variants |
| `screen_13` | Student Dashboard (Profile card, Scheduled lessons, Join/Cancel) | `/dashboard` | `StudentDashboardPage` | Student | Phase 6 | Main student dashboard |
| `screen_33`, `screen_34`, `screen_35`, `screen_37`, `screen_38` | Tutor Dashboard (Sessions Booked by Students, Cancel Session, Set Availability, Create/Evaluate Assignment) | `/tutor/dashboard` | `TutorDashboardPage` | Tutor | Phase 6 / 7 | `33`–`35`, `37`–`38` show modal/action states on Tutor Dashboard |
| `screen_40`, `screen_41`, `screen_42` | Tutor Schedule / Availability Calendar ("SCHEDULE YOUR SESSIONS", Oct 2024 calendar + time slots) | `/tutor/availability` | `TutorAvailabilityPage` | Tutor | Phase 3 | `40`–`42` show calendar/slot selection states |
| `screen_21`, `screen_22`, `screen_43` | Live Video Session (Jitsi/Video room + End session + Post-session Feedback/Review) | `/sessions/:bookingId/room` | `VideoSessionPage` | Student / Tutor | Phase 6 / 9 | `21` & `43` are duplicates; `22` adds feedback form |
| `screen_23` | Student Assignments List (Pending & Completed) | `/assignments` | `AssignmentsPage` | Student | Phase 7 | Pending vs Completed tabs/sections |
| `screen_24` | Assignment Detail & Submission (Countdown, Questions, File Upload) | `/assignments/:assignmentId` | `AssignmentDetailPage` | Student | Phase 7 | Upload solution file |
| `screen_14` | Student Chats (Conversation list + 1-to-1 message thread) | `/chats` | `ChatsPage` | Student | Phase 8 | Real-time STOMP + history |
| `screen_36` | Tutor Chats (Conversation list + 1-to-1 message thread) | `/chats` | `ChatsPage` | Tutor | Phase 8 | Shared `ChatsPage` |

---

## 3. Missing, Duplicated, or Unclear Screens

1. **Missing Screens**:
   - **Admin Dashboard / Management** (`/admin`): No Figma screens exist for `ADMIN` (user management, tutor verification/disable, subscription plan CRUD). We will build a clean Admin UI matching the exact design tokens.
   - **Error / Empty / Loading States**: No 404, 403, empty search results, empty chat, or skeleton loading states are in the Figma file. We will design them consistently with the `#f7f2ed` / `#fe6635` / `#172138` system.
   - **Mobile & Tablet Responsive Breakpoints**: All 43 frames are `1440px` desktop only.
   - **Privacy Policy & Terms of Service**: Linked in the footer (`screen_05`) alongside Refund Policy (`screen_28`), but no dedicated frames exist.
2. **Duplicated Screens**:
   - Sign Up (`screen_06`, `screen_07`, `screen_25`), Log In (`screen_08`, `screen_09`, `screen_26`), Plan Details (`screen_01`, `screen_04`, `screen_20`, `screen_27`), Live Session (`screen_21`, `screen_43`), About (`screen_11`, `screen_30`, `screen_31`).
3. **Unclear / Needs Confirmation**:
   - **Button Copy**: Figma's landing page has typos (`"Start Learing"` instead of `"Start Learning"`, `"Calculas"` instead of `"Calculus"`) and uses `"Sign in"` for the registration modal. We will fix the spelling typos (`Start Learning`, `Calculus`) and use `"Sign up"` / `"Log in"` unless you prefer the original copy.
   - **Google OAuth**: The Sign Up / Log In modals show `"Sign in with google"` / `"Log in with google"`. Keeping it hidden/disabled until OAuth2 client credentials are provided, or implementing email/password first in Phase 1.
   - **Card Form vs Razorpay**: `screen_18` and `screen_19` show raw credit-card inputs (`Name on card`, `Card number`, `Expired date`). For PCI compliance and the Razorpay sandbox requirement, we will replace raw card inputs with a **Razorpay Checkout** trigger + order summary.
