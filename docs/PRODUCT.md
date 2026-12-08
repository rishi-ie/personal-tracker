# Product description: personal tracker (working name **Kept**)

> Version 0.1, draft for approval. Date: 2026-12-08.

## 1. What this is

A personal app for tracking health, habits and daily tasks. It is built for one person, the owner, so it doesn't need accounts, social features, ads or a paywall.

The reason it exists is that existing trackers look ugly and are hard to use. **UI and UX are the product.** Every decision below is judged on two questions:

1. **Can I log it in two taps or fewer from the home screen or a widget?**
2. **Does the screen look calm, with one clear focal point?**

### Main features (in priority order)
1. **Habits:** yes/no, count-based and timed habits, each on its own schedule.
2. **Daily checklist:** a recurring routine plus one-off to-dos.
3. **Daily checks:** simple yes/no questions such as "No sugar today?", "Drank enough water?" and "Weighed in?"
4. **Health logs:** food (calories and protein), weight, sleep, water/drinks, activities.
5. **Contribution graph:** a GitHub-style heatmap of how each day went, overall and per metric.
6. **Widgets:** interactive Android home-screen widgets. macOS widgets come in phase 2.

### Non-goals for v1
- Cloud sync, login, multi-device (phase 2)
- AI insights, correlations, weekly reports (not wanted)
- Food database / barcode scanning (calories are entered by hand)
- Meal photos, body fat or other body metrics, mood or journal
- App lock

---

## 2. Platforms and target device

| | v1 | Later |
|---|---|---|
| Android app | ✅ full app | |
| Android widgets | ✅ all 5 | |
| macOS widgets | shared code compiles for macOS from day 1 | ✅ phase 2, needs sync (see §11) |
| iOS | not planned; architecture allows it | maybe |

**Primary device (read from the connected phone):** Samsung Galaxy A36 5G (SM-A366E), Android 15 / API 35, One UI, 1080×2340 at 450 dpi, which is **about 384×832 dp**. Layouts are designed for 384 dp width first, then checked on smaller and larger widths.

- `minSdk` 26, `targetSdk` 35, `compileSdk` 35+
- The app is offline-first. All data is on-device. Manual **JSON export/import** is the backup until sync exists.

---

## 3. Design language

**Direction:** "Apple Health, quieter." The UI is monochrome, data gets color, shapes are rounded, and every touch produces motion and haptic feedback.

### 3.1 Color
- **Dark is the default and is true OLED black** (`#000000` background, `#0E0E10` cards, `#1A1A1D` raised surfaces). Light mode also exists (off-white `#F6F6F4` background, white cards). Theme can follow the system or be forced.
- **Chrome is monochrome.** Text, icons, dividers and buttons are greys only.
- **Each metric owns one hue**, used only for its data (rings, bars, heatmap). This works like Apple Health's category colors, but slightly muted:

  | Metric | Hue (dark mode) |
  |---|---|
  | Overall day score / brand accent | user-selectable, default **lime `#C8F560`** |
  | Habits & checklist | green `#5FD38D` |
  | Water / drinks | blue `#5AB8FF` |
  | Food (kcal / protein) | orange `#FF9F5A` |
  | Sleep | indigo `#8C8CFF` |
  | Weight | teal `#4FD1C5` |
  | Activity | pink `#FF6B9A` |

- The heatmap uses **5 levels** (0–4) of one hue, so it reads like GitHub at a glance.

### 3.2 Typography
The app uses the owner's **Mumbrane** families, bundled with the app (static TTFs).

| Role | Font | Use |
|---|---|---|
| Display numbers | **Mumbrane Serif** Medium, 40–56 sp | "2.4 L", "72.3 kg", "7h 40m". The large serif numerals are the signature look |
| Screen titles | Mumbrane Serif Regular, 28–32 sp | "Today", "History" |
| UI text | **Mumbrane Sans** Regular / Medium / SemiBold | labels, lists, buttons |
| Captions / units | Mumbrane Sans Regular, 12–13 sp, 60% opacity | "of 3 L", "goal 72 kg" |

Numbers use tabular figures where they animate (counters must not jitter).

### 3.3 Shape, spacing, motion, haptics
- **Corners:** cards 24 dp, buttons and chips fully rounded (pill), heatmap cells 3 dp.
- **Spacing:** 4 dp grid with 16 dp screen gutter. Cards are separated by spacing alone, with no borders or shadows in dark mode.
- **Motion:**
  - Progress rings and bars fill with a spring animation.
  - Numbers count up and down.
  - Completing a habit shows a check that draws itself and gives the card a short pulse.
  - On first view, heatmap cells fade in left to right in a stagger.
  - Bottom sheets slide up with a spring.
  - Every animation stays under 400 ms and respects the system "reduce motion" setting.
- **Haptics:**
  - Light tick for steppers and pickers.
  - Confirm pulse when a habit or check is completed.
  - Heavier "success" pulse when a daily goal is crossed, such as water hitting its target.
  - Long-press tick.
- **Undo instead of confirm:** destructive or accidental actions show a 5-second **Undo** snackbar instead of a "Are you sure?" dialog.

### 3.4 Visual references
- **Apple Health** (owner's pick) is the main reference. It contributes the per-category color, the summary cards with one big number each, and drill-down to a detail chart.
- **PAYHOT crypto dashboard** ([layers.to](https://layers.to/layers/cmvph6k93000pla0dpshkcnne)) contributes an enormous single number on black as the focal point of the screen, with a row of chunky rounded action tiles under it. This becomes the Today header (day score) and the quick-log tiles.
- **Kaizen habit tracker** ([dribbble](https://dribbble.com/shots/26160703-Kaizen-Habit-Tracker-Mobile-APP-UI)) and **Napa habit tracking** ([behance](https://www.behance.net/gallery/249132293/UXUI-design-for-Napa-Habit-Tracking-Mobile-App)) were looked at for habit-list density. They confirm that large tap targets work better than dense tables.

---

## 4. Information architecture

Bottom navigation has 3 tabs, plus a global **＋ Log** button:

```
┌ Today ──────── History ──────── You ┐
│                (＋ Log floating)     │
```

- **Today:** one scrolling dashboard for the selected day, today by default. Swipe left and right to change days.
- **History:** the contribution graph, per-metric graphs, and day detail.
- **You:** goals, manage habits/checks/checklist/drinks/foods, reminders, theme, export/import.

**＋ Log** opens a bottom sheet with one large tile per log type: Water · Food · Weight · Sleep · Activity · To-do. Every logging flow is reachable in **one tap from here, two from anywhere**.

---

## 5. Screens

### 5.1 Today (home)
Top to bottom:

1. **Header:** date in serif ("Tuesday, 8 Dec"), then a large **day score** (e.g. `68%`) and the current overall streak ("🔥 12 days").
2. **Mini heatmap strip:** the last 7 weeks of the overall graph. Tapping it opens History.
3. **Habits:** today's scheduled habits as large rows.
   - Yes/no: tap to complete.
   - Count: tap to add 1, long-press to type a number.
   - Timed: tap to start/stop a timer, or long-press to enter minutes.
4. **Daily checks:** the yes/no questions as pill toggles (✓ / ✗ / unanswered).
5. **Checklist:** the recurring routine first, then one-off to-dos. Swipe right to complete, swipe left to delete (with undo). Inline "+ Add to-do".
6. **Health cards** in a 2-column grid of summary cards, each with one big serif number and a thin progress ring or bar:
   - **Water:** `1.75 / 3 L`. The card has quick-add buttons for your two favorite sizes.
   - **Food:** `1,420 kcal · 96 g protein`, against targets.
   - **Sleep:** `7h 10m`, plus quality dots.
   - **Weight:** `72.3 kg`, plus the 7-day trend arrow.
   - **Activity:** total minutes plus the latest activity.

   Tapping any card opens its detail screen. Each section can be hidden and reordered in You → Layout.

### 5.2 Detail screens (one per metric)
Water, Food, Sleep, Weight, Activity and each Habit get a detail screen with:
- A **chart** for week, month or year. Weight shows daily points plus a **7-day moving average** line and a goal line.
- That metric's **own heatmap**.
- An **editable log** of entries with timestamps. Tap to edit, swipe to delete.
- Streak stats: current, longest, and % of days goal hit.

### 5.3 History
- A **full contribution graph** that starts at the first day of use and grows with it. It scrolls horizontally, has month labels, and auto-scrolls to today.
- A metric switcher (chips): **Overall** · Habits · Water · Food · Sleep · Weight · Activity · each individual habit.
- **Tapping a cell opens Day Detail**, which is the Today layout for that date and is fully editable, so past days can be back-filled.
- Streak cards: current streak, longest streak, total "good" days.

### 5.4 You (settings and management)
- **Goals:** water, kcal, protein, sleep hours, goal weight.
- **Habits:** create and edit (see §6.4), archive, reorder.
- **Daily checks:** create and edit questions.
- **Checklist:** recurring routine items, and whether unfinished to-dos carry over.
- **Drinks & sizes:** drink types and container sizes.
- **Saved foods:** for one-tap re-logging.
- **Activity types.**
- **Reminders** (§8).
- **Day score:** which items count and their weights (§7).
- **Appearance:** theme, accent color, reduce motion, haptics on/off, week starts Mon/Sun.
- **Data:** export JSON, import JSON.

### 5.5 First launch
A 3-step onboarding of about 60 seconds total:
1. Goals: water, sleep, weight, kcal, protein. Prefilled with sensible defaults and skippable.
2. Pick starter habits and checks from suggestions, or write your own.
3. Reminders on/off. The notification permission is requested at this step.

---

## 6. Feature specs

### 6.1 Water and drinks
- **Daily goal** is editable (default 3,000 ml).
- **Container sizes** are fully custom (defaults: 250, 500, 750 ml).
- **Drink types** are custom (water, tea, coffee, juice, and so on). Each has an editable **hydration factor** (water 100%, coffee 80% by default), and only the effective amount counts toward the goal.
- **Log entry:** drink type, amount, time. A full editable list is on the detail screen.
- Quick-add from the Today card, the ＋ Log sheet and the widget. Every add shows an **Undo** snackbar.

### 6.2 Food
- **Entry fields:** name, meal type (Breakfast / Lunch / Dinner / Snack, auto-picked by time of day), **kcal**, **protein (g)**, time.
- **Saved foods and recents:** each food entry is remembered, so typing "eggs" suggests "2 eggs · 140 kcal · 12 g" for a one-tap re-log.
- **Daily targets:** kcal target (stay under it) and protein target (reach it). Both are editable.

### 6.3 Weight
- One entry per day, in kg, to one decimal. Logging again on the same day replaces the earlier value.
- Goal weight, plus a **7-day moving average** trend line. The Today card shows a trend arrow based on the average, not on the daily swing.

### 6.4 Sleep
- **Manual entry:** bedtime and wake time (can cross midnight), plus **quality 1–5**.
- Sleep is attributed to the **wake-up date**.
- Sleep goal in hours (default 7.5 h).

### 6.5 Activities
- **Entry fields:** activity type (custom list: gym, walk, run, study, reading, and so on), duration, optional note, time.
- An optional daily activity-minutes goal.

### 6.6 Habits
| Type | Example | Done when |
|---|---|---|
| **Yes/no** | Meditate | checked |
| **Count** | 8 sets of push-ups | count ≥ target |
| **Timed** | Read 30 min | minutes ≥ target (built-in timer or manual entry) |

- **Schedule:** every day · specific weekdays · X times per week.
- **Per habit:** name, emoji/icon, type, target, schedule, optional reminder time, and color (defaults to the habits green).
- **Partial progress counts.** A count or timed habit at 50% contributes 50% to its heatmap cell.
- Habits can be archived, which keeps their history.

### 6.7 Daily checks (yes/no questions)
- Custom questions, each with a **desired answer**. For example, "Ate sugar?" has desired answer **No**, and "Weighed in?" has desired answer **Yes**.
- Some checks can be **auto-answered** from logs, while still allowing a manual override:
  - "Drank enough water?" is answered from the water log.
  - "Weighed in?" is answered from the weight log.
  - "Hit protein?" is answered from the food log.
- Shown as pill toggles on Today and on the Checklist widget.

### 6.8 Checklist
- **Recurring routine items** reset every day (or on chosen weekdays). Example: "Make bed", "Vitamins".
- **One-off to-dos** belong to a specific day.
- **Carry-over** setting: unfinished one-off to-dos move to the next day, and the item is marked "↻ from Mon". On by default.
- Reorder by drag.

---

## 7. Day score and contribution graph

Each day gets a **score from 0–100%**, calculated as the weighted average of the enabled components:

| Component | Score for the day |
|---|---|
| Habits | average completion of habits scheduled that day |
| Daily checks | % answered with the desired answer |
| Checklist | % of items done |
| Water | min(intake / goal, 1) |
| Sleep | min(hours / goal, 1) |
| Food | protein: min(protein / target, 1). kcal: 1 if under the target, scaled down above it |
| Weight | 1 if logged, else 0 |
| Activity | min(minutes / goal, 1), if a goal is set |

- Weights are editable, and each component can be switched off. The default is equal weights.
- Days with no data at all are **empty**, which is different from a day scored 0%.

**Heatmap levels:** empty, 1–24%, 25–49%, 50–74%, 75–99%, 100%, shown in 5 shades of the metric's hue.

**Streaks:** a day counts toward the overall streak when its score is at least **50%** (editable). Each habit also has its own streak based on its schedule, so unscheduled days don't break it. **Rest days:** up to 1 per week (configurable) can be marked as a rest day, which keeps a streak alive.

---

## 8. Notifications
| Reminder | Behavior |
|---|---|
| **Water** | Every N minutes inside a time window (default every 90 min, 09:00–22:00). **Smart mode** skips the reminder when you're on pace. The notification has **"+250 ml" and "+500 ml" action buttons**, so you can log without opening the app |
| **Habit reminders** | Per-habit time. The notification has a **"Done"** action button |
| **Morning plan** | e.g. 08:00: "4 habits and 3 to-dos today". Opens Today |
| **Evening nudge** | e.g. 21:30, sent only if something is unlogged (weight, sleep, unanswered checks). Has quick actions |

All reminders are individually switchable, and quiet hours apply to all of them.

---

## 9. Android widgets (Jetpack Glance, interactive)

All widgets follow the app theme (OLED black or light), use rounded corners that match One UI, and update immediately after an in-app change.

| # | Widget | Sizes | Interaction |
|---|---|---|---|
| 1 | **Water quick-add** | 2×2, 4×1 | Progress ring plus big serif number. Buttons for your 2 favorite sizes add directly, with haptics |
| 2 | **Contribution graph** | 4×2, 4×3 | The last ~16–20 weeks of the overall heatmap plus the streak. Tap opens History |
| 3 | **Today's checklist & habits** | 4×3, 4×4 (scrollable) | Tick habits, checks and to-dos directly. Count habits get +1 |
| 4 | **Today summary** | 4×2 | Day score, water, kcal/protein, sleep, weight. Tap a cell to open its detail |
| 5 | **Weight trend** | 2×2, 4×2 | Sparkline of 30 days plus the moving average and today's value. Tap opens the weight entry |

---

## 10. Technical architecture

```
personal-tracker/
├── shared/            KMP module: commonMain (all logic)
│   ├── domain/        models, day-score engine, streak calc, schedules
│   ├── data/          SQLDelight DB, repositories, JSON export/import
│   └── targets:       androidTarget, macosArm64 (for future widget), (iosArm64 later)
├── composeApp/        Compose Multiplatform UI (screens, design system, theme, fonts)
└── androidApp/        Android entry point, Glance widgets, notifications, WorkManager
```

| Concern | Choice | Why |
|---|---|---|
| UI | **Compose Multiplatform** (Material 3 base, heavily themed) | Best animation and haptics control. Same UI can later run on desktop or iOS |
| DB | **SQLDelight** | Mature KMP SQLite that runs on Android and macOS native, which the macOS widget will need |
| DI | Koin | Lightweight and KMP-friendly |
| Dates | kotlinx-datetime | |
| Serialization | kotlinx-serialization | JSON export/import |
| Navigation | Compose Multiplatform Navigation | |
| Widgets | Jetpack Glance | |
| Reminders | AlarmManager (exact times) + WorkManager (periodic) | |
| Architecture | MVVM / unidirectional state (ViewModel + StateFlow) | |

### Core data model (simplified)
```
Goal(type, value)                       — water_ml, kcal, protein_g, sleep_min, weight_kg, activity_min
DrinkType(id, name, hydrationFactor, color, sortOrder)
ContainerSize(id, ml, label)
WaterEntry(id, date, time, drinkTypeId, ml)
FoodEntry(id, date, time, mealType, name, kcal, proteinG)
SavedFood(id, name, kcal, proteinG, useCount)
WeightEntry(date PK, kg)
SleepEntry(wakeDate PK, bedtime, wakeTime, quality)
ActivityType(id, name, icon)
ActivityEntry(id, date, time, typeId, minutes, note)
Habit(id, name, icon, kind[BOOL|COUNT|TIMED], target, schedule, reminderTime, color, archived, sortOrder)
HabitLog(habitId, date, value)
Check(id, question, desiredAnswer, autoSource?, archived, sortOrder)
CheckAnswer(checkId, date, answer)
ChecklistItem(id, title, recurring, weekdays?, date?, carriedFrom?, sortOrder)
ChecklistDone(itemId, date)
RestDay(date)
Settings(key, value)
```

---

## 11. Roadmap

| Phase | Scope |
|---|---|
| **v1 (build now)** | Everything in §5–§9 on Android. JSON export/import |
| v1.1 | Polish pass on the real phone. Optional Health Connect import for sleep and weight |
| **v2** | Sync (self-hosted or simple cloud). **macOS app + WidgetKit widgets** (SwiftUI widget extension using the shared KMP `macosArm64` framework). The macOS widget needs v2 because, without sync, a Mac has no data to show |
| later | iOS, Wear OS tile |

---

## 12. App name ideas

| Name | Idea |
|---|---|
| **Kept** | Promises to yourself, kept. Short, calm, and works as a verb ("12 days kept") |
| **Grain** | Every day is one small grain, or one cell in the graph |
| **Cadence** | The rhythm of your days |
| **Daybook** | A ledger of each day. Suits the serif type |
| **Mosaic** | The heatmap as a picture of your year |

My pick is **Kept**.

---

## 13. Decisions needed before building
1. **App name:** Kept, or another?
2. **Accent color** for the overall score: lime `#C8F560` (default), white (pure monochrome), or something else?
3. **macOS widget:** OK to defer it to phase 2 with sync, as §11 explains?
4. **Week starts on:** Monday or Sunday?
5. **Day-score defaults:** equal weights for all components, and a 50% "good day" threshold for streaks. OK?

## 14. Dev environment notes
- Android SDK is at `~/Library/Android/sdk`, and adb sees the phone. **Android Studio isn't installed.** The build works from the CLI, but Studio is nice for previews.
- The installed JDK is **26**. The Android Gradle Plugin needs **JDK 17 or 21**, so the build needs a JDK 21 (e.g. `brew install --cask temurin@21`) set as the Gradle JDK.
- Fonts come from `~/Downloads/fonts/Mumbrane Fonts TTF/Static/`: Sans Regular/Medium/SemiBold and Serif Regular/Medium.
