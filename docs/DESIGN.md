# DESIGN.md — Charlie Design System (Refero Styles)

> Fuente original: https://styles.refero.design/style/34aa811f-6084-484c-b4c0-f587b514e970
> Basado en el portafolio editorial brutalista **Charlie** (`charlielemaignan.com`).

## North Star
Monastery stone-cut typography on obsidian. A portfolio that uses one red wall to make silence deafening.

## Quick Color Reference
- `text`: `#ffffff` (Bone White)
- `background`: `#000000` (Obsidian Void)
- `border`: `#ffffff` (`1px`)
- `muted text`: `#838383` (Ash Gray — captions/tertiary metadata only, fails contrast for body on black at `3.8:1`)
- `accent surface`: `#ed1c24` (Alarm Red — full-bleed hero/detonation blocks only)
- `primary action`: `#ffffff` (filled action, `#000000` text)

## Color Palette

| Name | Hex | Role | Group |
| :--- | :--- | :--- | :--- |
| Obsidian | `#000000` | Page canvas, deep surface — the void everything floats on | neutral |
| Bone White | `#ffffff` | Primary type, nav pill borders, active state fill, hairlines, iconography | neutral |
| Ash Gray | `#838383` | Muted secondary metadata, inactive tertiary captions | neutral |
| Alarm Red | `#ed1c24` | Hero detonation block — the sole chromatic moment, used as full-bleed surface against black | brand |

## Surfaces & Elevation Philosophy
- **Obsidian Void (`#000000`) — Level 0:** Baseline canvas that all white type and red detonations sit on.
- **Alarm Red (`#ed1c24`) — Level 1:** Sole chromatic surface — full-bleed hero blocks, the system's one emotional release valve.
- **Elevation:** Zero shadow. Zero elevation. Zero gradients. The design communicates through scale contrast and chromatic detonation, not depth. Surfaces meet at hard edges (`0px` radius) with no softening.

## Typography
- **Display Face:** `Brasparz Variable` (substitute: `Antonio`, `Druk Wide`)
  - Signature display face for hero detonations and the wordmark.
  - Extreme viewport-bleeding scale (`145px`–`360px` desktop, fluidly scaled on mobile).
  - `line-height: 0.70`–`0.78`, `letter-spacing: -0.079em` at `360px` scaling to `-0.020em` at `145px`.
  - `font-feature-settings: "ss01" 0, "ss02" 0`.
  - Never use for body text or UI labels.
- **Body / UI Face:** `NeueHaas` (substitute: `Inter`, `Neue Haas Grotesk`, `Helvetica Neue`)
  - Sizes: `19px`, `20px`, `40px`.
  - Weights: `400` (body, nav, captions), `700` (mid-scale editorial headings).
  - `line-height`: `1.08` (subheading `40px`), `1.25` (labels), `1.32` (body `19px`).
  - `font-feature-settings: "calt", "case", "liga", "ss01", "ss02"`.
  - Never set body copy below `19px` on desktop.
- **Editorial Credits Serif:** `Trajan-style serif` (substitute: `Cormorant SC`, `EB Garamond`)
  - Small-caps credit lines / uppercase captions (~`14px`, `letter-spacing: 0.05em`).

## Layout & Spacing
- **Full-bleed canvas:** No boxed max-width page card; sections address the viewport edges.
- **Rhythm:** Silence, white type, full-bleed red detonation, silence, white type, detonation.
- **Spacing tokens:**
  - `elementGap`: `15px`
  - `sectionGap`: `59px`
  - `cardPadding`: `20px`
- **Radii:**
  - `cards`: `0px`
  - `surfaces`: `0px`
  - `pills` (nav items): `100px`
  - `buttons`: `100px`

## Components
1. **Outlined Nav Pill:** `100px` border-radius, `1px solid #ffffff` border, transparent fill, `#ffffff` text, `19px` weight `400`, padding `7px 20px`. Inactive state.
2. **Active Nav Pill:** `100px` border-radius, `#ffffff` fill, `#000000` text. Same padding `7px 20px`. Fill inversion is the only state indicator.
3. **Display Wordmark:** `Antonio` / `Brasparz Variable` at architectural scale, `line-height: 0.70`, tight negative tracking, `#ffffff` on `#000000`.
4. **Red Detonation Block:** Full-bleed `#ed1c24` surface, no border, `0px` radius, `#000000` display typography starting flush near the viewport edge.
5. **Editorial Caption:** Small-caps serif (`Cormorant SC`), `14px`, uppercase, `letter-spacing: 0.05em`, `#000000` on red or `#ffffff` on black.
6. **Imagery / Mockups:** Full-bleed or large sharp containers, `0px` radius, no shadow, no decorative card chrome.

## Do's
- Use display type only at large architectural scale with compressed `line-height`.
- Keep letter-spacing tight on display type (`-0.02em` to `-0.08em`).
- Use `100px` radius strictly on navigation items and primary pill buttons.
- Let `#ed1c24` blocks run full-bleed at viewport width.
- Keep text `#ffffff` (on black) or `#000000` / `#ffffff` (on red).
- Keep body and UI text readable (`>= 19px` on desktop).

## Don'ts
- Don't introduce gradients, shadows, backdrop blur, or glassmorphism.
- Don't use the display font for body text or dense UI labels.
- Don't add a second chromatic accent color — Alarm Red `#ed1c24` is the sole chromatic vocabulary.
- Don't use `#838383` for body paragraphs (contrast fails on `#000000`).
- Don't apply rounded card boxes, nested cards, or borders to content surfaces.
- Don't use emojis, sparkle icons, fake testimonials, or placeholder copy.
