# DESIGN.md — Âm Lịch (Monochrome Swiss-Zen Edition)

> Synthesized from `D:\project_lehuubang` design skills:
> `impeccable` (v4.13.16 — `android.md`, `operate.md`, `craft-floor.md`),
> `hallmark` (v2.0.0 — Floor rules & anti-slop),
> `ui-ux-pro-max` (v2.15.0 — WCAG 4.5:1 & 48dp touch targets),
> `design-system` (3-tier token architecture),
> `logo-design-skill` (minimal geometric brand mark),
> `stitch-utilities/taste-design` (semantic spec),
> `no-ai-slop` (zero AI clichés, clean copy).

## 1. Visual Atmosphere & Mode
- **Mode:** `Operate` (daily utility calendar & task ledger).
- **Direction:** Swiss-editorial monochrome inspired by Zen paper calendars. High contrast, flat architectural hairlines, generous breathing room, zero nested cards, zero blue tint, zero decorative gradients or shadows.
- **Brief overrides:** True OLED black (`#000000`) is mandatory in dark mode (honoring explicit user requirement over generic off-black defaults).

## 2. Three-Tier Color Tokens (Strictly Achromatic `R == G == B`)

### Primitive Layer (Neutral Grayscale)
| Token | Hex |
|---|---|
| `gray-0` | `#000000` |
| `gray-6` | `#0F0F0F` |
| `gray-10` | `#1A1A1A` |
| `gray-17` | `#2B2B2B` |
| `gray-26` | `#424242` |
| `gray-35` | `#595959` |
| `gray-40` | `#666666` |
| `gray-56` | `#8F8F8F` |
| `gray-62` | `#9E9E9E` |
| `gray-74` | `#BDBDBD` |
| `gray-84` | `#D6D6D6` |
| `gray-92` | `#EAEAEA` |
| `gray-96` | `#F4F4F4` |
| `gray-100` | `#FFFFFF` |

### Semantic Layer (WCAG 2.1 AA Verified)
| Role | Dark (OLED `#000000`) | Light (Paper `#FFFFFF`) | Contrast vs Canvas / Surface |
|---|---|---|---|
| `background` | `#000000` | `#FFFFFF` | — |
| `surface` | `#0F0F0F` | `#F4F4F4` | — |
| `surfaceElevated` | `#1A1A1A` | `#EAEAEA` | — |
| `border` | `#2B2B2B` | `#D6D6D6` | structural hairline |
| `ripple` | `#2E2E2E` | `#DFDFDF` | pressed state |
| `textPrimary` | `#FFFFFF` | `#000000` | 21.0:1 / 19.1:1 |
| `textSecondary` | `#BDBDBD` | `#424242` | 11.1:1 / 10.1:1 |
| `textMuted` | `#8F8F8F` | `#666666` | >= 5.2:1 (both modes!) |
| `textDisabled` | `#595959` | `#9E9E9E` | adjacent-month faded days |
| `accentBg` | `#FFFFFF` | `#000000` | selected date / primary action |
| `accentText` | `#000000` | `#FFFFFF` | 21.0:1 |

## 3. Typography (Native Roboto, `sp` Units, Tabular Numerals)
- **Display Hero (Lunar Day):** `56sp`, Bold, `tnum`, tracking `-0.03em`.
- **Headline (Month Title):** `24sp`, Bold, `tnum`, tracking `-0.02em`.
- **Calendar Solar Numeral:** `15sp`, Medium/Bold, `tnum`.
- **Calendar Lunar Numeral:** `10.5sp`, Regular/Bold (Mùng 1 / Rằm), `tnum`.
- **Body / Note Title:** `14sp`, Regular/Medium, line spacing `2dp`.
- **Label (Ledger headers, weekday strip):** `12sp`, Sentence case (NO tracked ALL-CAPS eyebrows).
- **Chips (Giờ hoàng đạo):** `12sp`, Medium, `tnum`.

## 4. Layout, Spacing & Elevation
- **Single Canvas Rhythm:** Full-width `1dp` horizontal hairlines separate major bands (Header → Calendar Grid → Selected Day Hero → Can Chi Ledger → Giờ Hoàng Đạo → Ghi chú). **Zero nested cards.**
- **Max Content Measure:** `520dp` centered horizontally on tablets/landscape.
- **Spacing Scale:** `4dp`, `8dp`, `12dp`, `16dp`, `20dp`, `24dp` (outer gutter `16dp`).
- **Elevation:** Flat architectural surface hierarchy (hairline borders & subtle neutral tonal shift only, zero drop shadows).
- **Touch Targets:** Every interactive control meets Android's **48×48dp** minimum with native `RippleDrawable` feedback.

## 5. Icons & Brand Mark
- Authored single-stroke `VectorDrawable` icons (`24dp` viewport, `1.75dp` stroke, rounded caps/joins), zero Unicode/emoji glyphs standing in for icons.
- Launcher mark: Minimal geometric crescent nestled inside an optically balanced squircle calendar frame, verified at 16–48px clarity and one-color contrast.

## 6. Motion & Low-End Performance
- Fixed recycled 42-cell calendar grid (zero allocation on tap/month switch).
- Hardware-accelerated `RippleDrawable` (`120ms` feedback) + subtle `alpha`/`scale` confirmation on date/theme switch (`150ms`), automatically skipped when Android's `ANIMATOR_DURATION_SCALE == 0`.

## 7. Anti-Patterns Enforced
- No blue tint in dark mode (`R == G == B` unit-tested).
- No nested bordered cards.
- No Unicode/emoji symbols as UI icons.
- No tracked ALL-CAPS eyebrow labels or decorative middle-dot chains.
- No text below 4.5:1 contrast in either theme (unit-tested).
- No touch targets below 48×48dp.
