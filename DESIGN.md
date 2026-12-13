# Artha (अर्थ) Design System

> **Palette update (v0.5.0).** The colours now come from the Artha logo: deep maroon, saffron and warm cream.
> Wherever this document says "forest green", read "maroon"; the token names (`forest-900` and so on) were kept
> to avoid renaming everything. The values in `Theme.kt` are the source of truth. Key values (light): maroon
> `#5A0A10` / `#8B0A0F` / `#A9302A`, peach tint `#FBE0CA`, saffron highlight `#E67E00`, cream background `#FFF6EB`,
> warm ink `#2B1412`. The app now has four tabs: Home, Review, Analysis, Transactions, plus a left menu (accounts, categories, feedback, updates, profile, settings).


Version 1.0, December 2026. This is the source of truth for how Artha looks, moves and speaks.
Every screen and component should follow it, and anything not covered here should follow its principles.

---

## 1. Design intent

**Artha should feel calm, caring, positive and premium.**

Money is stressful for most people. Artha's job is to make looking at your money feel safe and even
pleasant: a quiet room, not a trading floor. Every choice below serves one of four feelings:

| Feeling | What it means in practice |
|---|---|
| **Calm** | Few colours, lots of space, no flashing alerts, nothing loud or urgent. |
| **Caring** | Reassuring language, soft colours for spending, praise for good habits, no blame. |
| **Positive** | Progress and growth are visible. Successes get small celebrations. |
| **Premium** | Real depth (layered surfaces, soft shadows), precise type and spacing, motion that has weight. |

### Inspiration and how we differ

The reference kit (Finance Management UI Kit, Figma Community) contributed four ideas we keep:

1. A coloured header band that holds the key numbers, with content on a rounded panel that rises over it.
2. Very soft, rounded shapes.
3. Line icons inside softly tinted tiles.
4. A reassuring progress line under the balance.

We deliberately **do not** copy its layout, illustrations or colours. Artha differs by:

- Using a **deeper, calmer green** instead of saturated mint, so colour is a backdrop, not a shout.
- **One accent family.** No second brand colour (the kit's blue) competing with green.
- **Clear hierarchy.** Numbers dominate; labels whisper.
- **Motion as a core feature**, not an afterthought.
- **Category tints** that vary per category instead of one blue for everything.

---

## 2. Principles

1. **Numbers first.** The amount is always the largest, clearest thing in its group.
2. **One thing at a time.** Each screen has one primary action. The Review screen shows one SMS at a time.
3. **Colour means something.** Green = Artha / growth / income. Coral = spending. Gold = celebration. Nothing else is coloured.
4. **Depth shows structure.** Things that sit on top (sheets, the content panel, the review card) are visibly lifted.
5. **Motion explains.** Every animation tells you where something came from or went. No motion for decoration alone.
6. **Kind words.** Never "You overspent!". Say "You're ₹1,200 over your Food budget. Next month is a fresh start."
7. **Respect the person.** Honour system dark mode, font size and "Remove animations". Work one-handed.

---

## 3. Colour

### 3.1 Brand palette

| Token | Light | Dark | Use |
|---|---|---|---|
| `forest-900` | `#0E3B32` | `#0E3B32` | Header band gradient end, deepest brand |
| `forest-700` | `#17594A` | `#1F6B59` | Header band gradient start, primary button |
| `forest-500` | `#2A8A72` | `#3FA889` | Active states, links, progress fill |
| `forest-100` | `#DCEFE8` | `#16302A` | Selected chip background, subtle highlights |
| `sage-50` | `#F3F8F5` | `#0F1A17` | Tinted background behind lists |
| `gold-500` | `#D9A441` | `#E6B65C` | Celebrations, goals reached, the single highlight |
| `gold-100` | `#F8EBCF` | `#3A2F17` | Gold badge backgrounds |

**Header band** = linear gradient, 160°, `forest-700` → `forest-900`, plus a 3% monochrome noise
overlay for a tactile, premium finish.

### 3.2 Neutrals

| Token | Light | Dark | Use |
|---|---|---|---|
| `bg` | `#FAF8F4` (warm off-white) | `#0B1210` | App background |
| `surface` | `#FFFFFF` | `#141D1A` | Panel, cards, sheets |
| `surface-raised` | `#FFFFFF` | `#1B2622` | Review card, dialogs |
| `ink-900` | `#14201C` | `#EEF3F1` | Amounts, titles |
| `ink-600` | `#4A5753` | `#AEBAB6` | Body text |
| `ink-400` | `#8A9592` | `#76827E` | Labels, captions, timestamps |
| `line` | `#ECE8E1` | `#24302C` | Dividers, outlines |

Never use pure black `#000` or pure white text on pure black.

### 3.3 Meaning colours

| Token | Light | Dark | Use |
|---|---|---|---|
| `income` | `#2E8B5E` | `#5CC793` | Income amounts, "+" |
| `spend` | `#D0705A` (soft coral) | `#E8907A` | Expense amounts, "−" |
| `transfer` | `ink-600` | `ink-600` | Transfers (neutral, it isn't gain or loss) |
| `warn` | `#C98A2E` | `#E0A54D` | Budget at 80%+ |
| `over` | `#C4553F` | `#E07A63` | Budget exceeded (bar only, never a full-screen red) |

Amounts carry a sign **and** a colour, so meaning never depends on colour alone.

### 3.4 Category tints

Each category has a soft tint (tile background) and a deep tone (icon stroke). In dark mode the tint
becomes the deep tone at 18% opacity and the icon becomes the tint.

| Category | Tint | Icon tone | Icon (Lucide name) |
|---|---|---|---|
| Food | `#FCE6D8` | `#B5602E` | `utensils` |
| Transportation | `#DDEBFA` | `#2F6DB0` | `train-front` |
| Shopping | `#F6DDEB` | `#A3467A` | `shopping-bag` |
| Bills | `#E7E2F8` | `#5E4BA8` | `receipt` |
| Telephone | `#DDF1F4` | `#2B8392` | `smartphone` |
| Health | `#FBE0E0` | `#B54848` | `heart-pulse` |
| Education | `#E2ECFB` | `#3B5FA8` | `graduation-cap` |
| Entertainment | `#F9E6F4` | `#9A3F86` | `clapperboard` |
| Car | `#E4EDF1` | `#45667A` | `car` |
| Clothing | `#F4E9DD` | `#8C6239` | `shirt` |
| Home | `#E5F0E4` | `#4C7A45` | `house` |
| Insurance | `#E3EAF0` | `#4A6277` | `shield-check` |
| Social | `#FDEBD7` | `#B0702A` | `users` |
| Person | `#EDEAE5` | `#6B635A` | `user-round` |
| Tax | `#ECE7DC` | `#7A6A45` | `landmark` |
| Salary | `#DCF0E5` | `#2E7A55` | `briefcase` |
| Refunds | `#E0F0EE` | `#2F7D74` | `undo-2` |
| Interest | `#F6EBCD` | `#A07A1F` | `piggy-bank` |
| From Person | `#E6EFE0` | `#557A3A` | `hand-coins` |
| Other / custom | `#ECEFEE` | `#5A6663` | `circle-dot` |

New user-made categories pick the next unused tint from this list.

---

## 4. Typography

**Typeface:** Manrope (variable, bundled with the app, Open Font License). Fallback: system sans.
All numbers use **tabular figures** (`fontFeatureSettings = "tnum"`) so amounts line up.

| Style | Size / line height | Weight | Tracking | Use |
|---|---|---|---|---|
| `display` | 40 / 44 | 700 | −1% | Total balance on Home |
| `amount-l` | 32 / 38 | 700 | −1% | Review card amount, Add amount |
| `title` | 22 / 28 | 700 | 0 | Screen titles |
| `amount-m` | 18 / 24 | 650 | 0 | Stat cards, account balances |
| `body-strong` | 16 / 22 | 600 | 0 | Row titles (payee, note) |
| `body` | 15 / 21 | 450 | 0 | General text |
| `amount-s` | 15 / 20 | 600 | 0 | Row amounts |
| `label` | 13 / 18 | 500 | +1% | Captions, metadata, chip text |
| `overline` | 11 / 14 | 600 | +6%, uppercase | Section labels ("ACCOUNTS") |

**Money formatting:** Indian grouping, ₹ symbol, paise only if non-zero: `₹1,23,456`, `₹15,518.24`.
The ₹ sign is shown at 70% of the amount's size and `ink-400` in `display` and `amount-l`, so the
number itself leads.

---

## 5. Space, shape, depth

### 5.1 Spacing (4-point grid)

`4 · 8 · 12 · 16 · 20 · 24 · 32 · 40 · 56`

- Screen side margin: **20**
- Gap between sections: **28**
- Gap inside a card: **16**
- List row height: **68** (min touch target 48)

### 5.2 Corner radius

| Token | Radius | Use |
|---|---|---|
| `r-xs` | 8 | Small badges |
| `r-s` | 12 | Chips, inputs |
| `r-m` | 18 | Category tiles, buttons |
| `r-l` | 24 | Cards |
| `r-xl` | 32 | Content panel top corners, bottom sheets, review card |
| `pill` | 999 | Segmented control, progress bar, nav indicator |

### 5.3 Elevation

Shadows are soft, tinted with the brand (not grey), and always paired with a 1px `line` border in light mode.

| Level | Shadow (light) | Use |
|---|---|---|
| `e0` | none | Flat list rows |
| `e1` | `0 1 2 rgba(14,59,50,.06)`, `0 4 12 rgba(14,59,50,.05)` | Cards, account chips |
| `e2` | `0 2 6 rgba(14,59,50,.08)`, `0 12 28 rgba(14,59,50,.10)` | Content panel over header |
| `e3` | `0 6 14 rgba(14,59,50,.12)`, `0 24 48 rgba(14,59,50,.16)` | Review card, sheets, dragged card |

Dark mode replaces shadows with a lighter surface (`surface-raised`) plus a 1px top highlight `rgba(255,255,255,.05)`.

### 5.4 Glass

Top app bar (once collapsed) and the bottom navigation use frosted glass: `surface` at 80% opacity plus
24dp background blur (Android 12+). On older phones, use solid `surface`.

---

## 6. Iconography

- **Set:** Lucide (outline), 1.75 stroke, rounded caps and joins. Converted to Android vector drawables.
- **Sizes:** 20 inline, 24 navigation and actions, 22 inside category tiles.
- **Category tile:** 44×44, `r-m`, category tint background, icon in category tone.
- **No emoji anywhere** in the interface. (Users may still type emoji in their own notes.)

---

## 7. Motion

Motion is how Artha feels premium. It should feel **physical, soft and settled**: things have weight,
ease in gently, and land without bouncing too much.

### 7.1 Tokens

| Token | Value | Use |
|---|---|---|
| `spring-soft` | damping 0.85, stiffness 380 | Default for position and size |
| `spring-lively` | damping 0.7, stiffness 500 | Card fly-in, success check |
| `spring-gentle` | damping 1.0, stiffness 200 | Large panels, header collapse |
| `ease-out` | cubic-bezier(0.22, 1, 0.36, 1) | Fades, colour changes |
| `dur-xs` | 90 ms | Press feedback |
| `dur-s` | 180 ms | Small fades, chip select |
| `dur-m` | 280 ms | Screen content, sheet open |
| `dur-l` | 450 ms | Number count-up, chart grow |
| `dur-xl` | 700 ms | Celebration |
| `stagger` | 35 ms per item, max 8 items | List entrance |

### 7.2 Standard behaviours

| Moment | Animation |
|---|---|
| **Any press** | Scale to 0.97 in `dur-xs`, shadow drops one level, light haptic (`CLOCK_TICK`). Release springs back with `spring-soft`. |
| **App open** | Header band fades in; content panel slides up 40dp + fades (`spring-gentle`); balance counts up from 0 (`dur-l`); progress bar fills from left. |
| **Tab switch** | Outgoing content fades and moves 12dp left; incoming fades in from 12dp right (`dur-m`). Nav indicator pill slides between tabs (`spring-soft`). |
| **List entrance** | Rows fade in and rise 8dp, staggered 35ms. Only on first load, never on scroll. |
| **Scroll on Home** | Header collapses: balance shrinks from `display` to `amount-m` and moves into the top bar; content panel corners flatten from 32 to 0; bar turns to glass. All scroll-linked (no timing). |
| **Open a transaction** | Shared-element transition: the row's tile, title and amount morph into the detail sheet's header (`spring-gentle`). |
| **Bottom sheet** | Rises with `spring-gentle`, background dims to 32% black. Drag down to dismiss with velocity. |
| **Number changes** | Digits roll vertically to the new value (odometer), `dur-l`. |
| **Chart load** | Bars grow from baseline, staggered 40ms. Donut sweeps clockwise (`dur-l`). |
| **Budget bar** | Fills with `spring-soft`; colour cross-fades green → amber → coral as it passes 80% and 100%. |
| **Delete** | Row slides left, collapses height (`dur-m`); an Undo snackbar appears for 5s. |

### 7.3 Signature moments (where the 3D lives)

These three are the only places with true 3D. Everything else uses soft depth.

**A. Balance card tilt (Home).**
The balance block sits on a slightly raised card inside the header. It tilts up to ±4° on X/Y with
phone motion (rotation sensor, low-pass filtered) with a soft light sheen that slides across it.
Stops when the app is in the background or battery saver is on.

**B. Review card stack (Review).**
- Up to 3 cards are stacked; cards behind are scaled 0.94 / 0.88 and offset 10 / 20dp down.
- Touching the top card lifts it (scale 1.02, shadow `e3`).
- Dragging rotates it up to ±8° around its bottom centre with camera distance 12; a green
  "Approve" or neutral "Skip" stamp fades in by drag distance.
- Release past 35% width or with fast velocity: flies off along its path (`spring-lively`), medium haptic.
  The next card rises and scales to 1.0 (`spring-soft`).
- Release below threshold: springs back to centre.
- Buttons do the same animation as a swipe, so swiping is never required.

**C. Queue cleared celebration.**
When the last card is approved: a gold ring draws around a check mark (`dur-xl`), a soft burst of
12 small gold and green particles, success haptic, then the message
"All caught up. Nice work today." with a summary ("12 approved · ₹3,450 spent · ₹500 received").

### 7.4 Reduced motion

If the system "Remove animations" setting is on (animator scale 0) or battery saver is on:
no tilt, no particles, no count-ups, no stagger; transitions become 120ms cross-fades. Swipe still
works but without rotation.

---

## 8. Voice and microcopy

**Tone:** a calm, kind friend who is good with money. Short sentences. No jargon, no exclamation marks
except in celebrations, never guilt.

| Situation | Write | Don't write |
|---|---|---|
| Greeting | "Good evening, Asha" | "Hi, Welcome Back" |
| Under budget | "You've used 42% of this month's budget. You're on track." | "42% of expenses" |
| Near budget | "Food is at 85% this month. A little room left." | "Warning: budget almost exceeded" |
| Over budget | "Food is ₹1,200 over this month. Next month's a fresh start." | "You overspent!" |
| Review waiting | "12 transactions are ready for a quick look" | "12 pending SMS" |
| Reminder notification | "Your day in money, ready in 2 minutes" | "Review your transactions" |
| Empty transactions | "Nothing here yet. Your first entry is one tap away." | "No data" |
| Error | "Couldn't read that file. Is it an Artha or .mbak backup?" | "Import failed: MAC check failed" |

---

## 9. Components

### 9.1 Header band
Gradient `forest-700 → forest-900` with grain. Height 280 expanded, 64 collapsed. Contains greeting
(`label`, white 70%), total balance (`display`, white), this-month progress line and caption.

### 9.2 Content panel
`surface`, top corners `r-xl`, `e2`, overlaps the header by 32dp. All main content lives here.

### 9.3 Progress line
Height 10, `pill`, track white 18% (on header) or `line` (on surface). Fill `gold-500` on header,
`forest-500` on surface; turns `warn`/`over` past thresholds. Caption below in `label`.

### 9.4 Stat card
`surface`, `r-l`, `e1`, padding 16. Overline label + `amount-m`. Income and spend shown as a pair.

### 9.5 Account chip (horizontal scroller)
160×88, `r-l`, `e1`. Bank mark (coloured initial circle), name (`label`), balance (`amount-m`).
Tap opens account detail with shared-element transition.

### 9.6 Transaction row
68 tall. Category tile (44) · title (`body-strong`) + meta (`label`, `ink-400`: "Food · Savings · 9:41 PM")
· amount (`amount-s`, signed, coloured). Day header above each group: `overline` date + day net total.
Swipe left: delete (coral background reveals). Long press: multi-select.

### 9.7 Review card
`surface-raised`, `r-xl`, `e3`, padding 24. Top: sender and time (`label`). Centre: amount (`amount-l`,
signed colour) and payee (`title`). Category chips row (top 4 suggestions + "More"). Account and date
as quiet rows. "Show SMS" expands the raw message. Bottom: primary **Approve** (full width) and text
**Skip** · **Not a transaction**.

### 9.8 Buttons
- **Primary:** `forest-700` fill, white text, height 56, `r-m`. Pressed: `forest-900`.
- **Secondary:** `forest-100` fill, `forest-700` text.
- **Text:** `forest-500` text, no fill.
- **Destructive:** text only, `over` colour, always with a confirmation or undo.

### 9.9 Chips
Height 36, `r-s`. Unselected: `surface` + `line` border. Selected: `forest-100` fill, `forest-700` text,
check icon slides in. Category chips include the tiny category icon.

### 9.10 Segmented control
`sage-50` track, `pill`. White selected thumb with `e1` that slides between options (`spring-soft`).

### 9.11 Amount entry (Add / Edit)
Full-screen sheet. Large amount at top (`display`), with a custom 3×4 number pad (keys 64 tall, `r-m`,
press scale). Type toggle (Expense / Income / Transfer) as segmented control. Category grid of tiles below.

### 9.12 Bottom navigation
Glass bar, height 72, floating 12dp above bottom with `r-xl` and `e2`. Three tabs: **Home**, **Review**
(with count badge in `gold-500`), **Activity**. Active tab: pill indicator `forest-100` behind icon + label.
A centre floating **+** button (56, `forest-700`, `e3`) overlaps the bar.

### 9.13 Snackbar
`ink-900` background, white text, `r-m`, above the nav bar. Slides up, auto-hides after 4s. Undo action in `gold-500`.

---

## 10. Screens

### 10.1 Home
1. Header band: greeting, total balance (tilt card), month progress line + caring caption.
2. Panel: Review banner (only if queue > 0): gold-tinted card, "12 transactions are ready for a quick look", arrow.
3. Accounts: horizontal chips.
4. This month: income / spend stat pair, tap → Reports.
5. Recent: last 5 transactions, "See all" → Activity.

### 10.2 Review
Header: "Today's review" + progress ("4 of 12") as a thin bar. Card stack. Button "Approve 7 known" at
top right when learned payees exist (confirms with a small sheet listing them). Empty state: celebration
or calm "Nothing to review. New bank SMS will land here."

### 10.3 Activity
Search field (glass, collapses on scroll). Filter chips: account, category, type, date range.
Month switcher. Grouped transaction list with day totals.

### 10.4 Reports (opened from Home)
Segmented: Week / Month / Year. Donut of spending by category (tap a slice to focus). Income vs spend
bars for 6 periods. Budgets list with progress lines. Top payees.

### 10.5 Add / Edit transaction
Amount entry sheet (9.11). Note, account, date as rows. Save is the primary button; Delete in edit mode.

### 10.6 Settings (gear icon, top right of Home)
Grouped list: SMS and reminders, Accounts and categories, Budgets, Backup and import, Security
(app lock), Appearance (theme), About. Each group is a card with rows and chevrons.

### 10.7 First-run
Three calm screens with one illustration-free headline each (big type on the green band):
"Your money, in one quiet place." → "Bank SMS become a 2-minute daily review." → permissions and import.

---

## 11. Accessibility

- Text contrast ≥ 4.5:1 (body), ≥ 3:1 (large amounts). Coral `spend` on white is 3.4:1, so expense
  amounts always use `amount-s` (600 weight) or larger and always carry a "−" sign.
- Support font scaling to 200%: rows grow in height, amounts never truncate (notes truncate first).
- Every icon-only button has a content description. Review card reads as
  "Expense, 500 rupees, Blinkit, suggested category Food".
- All swipe actions have button equivalents.
- Touch targets ≥ 48dp.

---

## 12. Implementation notes (Jetpack Compose)

- Put tokens in `ui/theme/`: `ArthaColors`, `ArthaType`, `ArthaShapes`, `ArthaMotion`, exposed via a
  `CompositionLocal` alongside `MaterialTheme`.
- Font: bundle Manrope variable TTF in `res/font`. Use `FontFeatureSettings("tnum")` for all amount styles.
- Icons: import Lucide SVGs as vector drawables in `res/drawable/ic_<name>.xml`.
- Springs: `spring(dampingRatio, stiffness)`; shared elements: `SharedTransitionLayout` (Compose 1.7+).
- Card stack: `Modifier.graphicsLayer { rotationZ, rotationY, cameraDistance = 12 * density }` driven
  by `Animatable` + `draggable`.
- Tilt: `SensorManager` game rotation vector, low-pass α = 0.1, collected only while Home is resumed.
- Blur: `Modifier.blur` / `RenderEffect` on API 31+, solid fallback below.
- Reduced motion: read `Settings.Global.ANIMATOR_DURATION_SCALE` and `PowerManager.isPowerSaveMode`
  into a `LocalReduceMotion` and branch in `ArthaMotion`.
- Haptics: `LocalHapticFeedback` / `View.performHapticFeedback` (CLOCK_TICK, CONFIRM, REJECT).

---

## 13. Build order

1. Tokens, font, icons, theme (light + dark).
2. Core components: buttons, chips, rows, cards, nav bar, sheet.
3. Home with header collapse and count-up.
4. Review card stack and celebration.
5. Activity, Add / Edit sheet with shared transitions.
6. Reports with animated charts.
7. Settings, first-run, reduced-motion pass, accessibility pass.

## Time-of-day palettes (0.9.0)

The app has four palettes instead of one light and one dark theme. By default they follow the clock and cross-fade over about a second.

| Period | Hours | Name | Header | Accent |
|---|---|---|---|---|
| Morning | 5 am to 11 am | Sky | #2672B5 | sun yellow #FFC145 |
| Afternoon | 11 am to 4 pm | Ocean | #0E7C86 | coral #FF7A59 |
| Evening | 4 pm to 8 pm | Dusk | #5B3FA0 | rose #FF8FA3 |
| Night | 8 pm to 5 am | Midnight | #0E1A33 | moon gold #F2C14E |

Income green and expense red stay the same in every palette. Midnight is the dark palette. Settings → Appearance can pin one. The launcher icon and logo keep their original colours.

## Themes (0.10.0)

Besides Auto, there are ten themes, each in light and dark: Maroon, Forest, Marigold, Indigo, Rose, Slate, Sandstone, Mint, Plum and Charcoal (true black in dark). A theme is a main colour and an accent; surfaces, text and lines are mixed from them in `Themes.kt`. Maroon keeps its hand-tuned values. Income green and expense red are the same everywhere. Appearance is in the left menu.

## Pickers and category icons (0.11.0)

Dates, times and option lists use Artha's own dialogs (`Pickers.kt`) so they follow the theme. Category icons are colourful illustrations (`CategoryArt`, from the Streamline sets, CC BY 4.0, credited in `THIRD_PARTY_NOTICES.md`); the tile behind them still uses the category colour.
