# E-Tutor Design Tokens

Extracted from `design/Subscription based Live one-on-one tutoring web.pdf` (1440px desktop frames).

---

## 1. Color Palette

| Token | Hex | Usage |
|---|---|---|
| `--color-brand-primary` | `#fe6635` | Primary CTA buttons, brand cap icon, highlighted headings (`Steps`), active pills |
| `--color-brand-primary-hover` | `#e55527` | Derived hover state for primary CTAs |
| `--color-brand-tint` | `#fff1e4` | Soft peach tint for icon badges, active chips, highlights |
| `--color-navy-900` | `#172138` | Top navbar background, footer background, dark feature blocks |
| `--color-navy-800` | `#1d2027` | Dark card / secondary dark surface |
| `--color-surface-cream` | `#f7f2ed` | Alternating section background (Hero, Categories, Footer-adjacent) |
| `--color-surface-white` | `#ffffff` | Cards, inputs, modals, alternating sections |
| `--color-surface-pill` | `#eae1d9` | "Most searched" tag chips, subtle warm dividers |
| `--color-surface-muted` | `#f6f7fb` | Subtle cool-gray secondary surface (tables/chat) |
| `--color-text-primary` | `#000000` | Headings and primary body text |
| `--color-text-secondary` | `#3e4152` | Body copy, descriptions |
| `--color-text-muted` | `#666666` | Captions, placeholders, secondary labels |
| `--color-text-subtle` | `#8b8b8b` | Muted metadata, timestamps |
| `--color-border-default` | `#d9d9d9` | Input borders, card borders |
| `--color-border-warm` | `#d6cdcd` | Warm card/divider borders |
| `--color-accent-blue` | `#116fff` | Links, info badges |
| `--color-accent-purple` | `#9747ff` | Category tint / secondary accent |
| `--color-accent-green` | `#e1f6e3` | Success / "IT and Software" / "Health" category tint |
| `--color-accent-lavender` | `#eaebff` | "Business" / "Marketing" category tint |
| `--color-accent-blush` | `#fff1f1` | Error tint / "Design" category tint |
| `--color-accent-gold` | `#fdbe01` | Star ratings |

---

## 2. Typography

> **Font Extraction Note:** The Figma PDF exported text as Type3 vector outlines (`Unnamed-T3`), so embedded font metadata is not present in the PDF font table. Visually, the geometric rounded sans-serif matches **Poppins** (with **Plus Jakarta Sans** / **Inter** as clean, high-legibility pairings). Both are free, open-source Google Fonts and will be **self-hosted** via `@fontsource/poppins` (subsetted Latin) for zero external font requests and fast LCP.

### Type Scale (from PDF span sizes on 1440px canvas)
- **Display Hero (`h1`)**: `64px`–`70px`, `font-weight: 700`, `line-height: 1.15`, `letter-spacing: -0.02em`
- **Section Heading (`h2`)**: `40px`–`48px`, `font-weight: 700`, `line-height: 1.2`
- **Card / Modal Title (`h3`)**: `24px`–`32px`, `font-weight: 600`, `line-height: 1.3`
- **Subheading / Nav (`h4`)**: `18px`–`20px`, `font-weight: 500`–`600`
- **Body**: `15px`–`16px`, `font-weight: 400`, `line-height: 1.6`
- **Caption / Label**: `12px`–`14px`, `font-weight: 500`
- **Micro / Badge**: `10px`–`11px`, `font-weight: 500`

---

## 3. Spacing, Radii, Shadows & Breakpoints

- **Container Max Width**: `1280px` (`max-w-7xl`) inside `1440px` desktop artboard (`px-4 sm:px-6 lg:px-8`)
- **Navbar Height**: `70px` (`h-[70px]`, `#172138` background)
- **Border Radii**:
  - Inputs / Small Buttons: `8px` (`rounded-lg`)
  - Cards / Category Pills: `12px`–`16px` (`rounded-xl` / `rounded-2xl`)
  - Auth Modals: `24px` (`rounded-3xl`)
  - Search Bar / Pill Buttons / Tags: `9999px` (`rounded-full`)
- **Shadows**:
  - Card / Input: `0 4px 16px rgba(0, 0, 0, 0.08)`
  - Elevated Modal / Featured Pricing Card: `0 12px 32px rgba(0, 0, 0, 0.14)`
- **Breakpoints** (responsive mobile-first Tailwind v4):
  - `sm`: `640px` (mobile landscape)
  - `md`: `768px` (tablet)
  - `lg`: `1024px` (small laptop)
  - `xl`: `1280px` (desktop)
  - `2xl`: `1440px` (Figma artboard reference)
