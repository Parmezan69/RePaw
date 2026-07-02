# DESIGN.md

This document defines the target redesign for the current Android fitness utility app in this repository. It is based on the existing Kotlin + XML project structure, current screens, resources, navigation graphs, drawables, and UI patterns.

The redesign must stay Kotlin + XML only, use ViewBinding, avoid Jetpack Compose, avoid a theme switcher, support API 35+ edge-to-edge layouts, and keep the app lightweight, local-first, polished, and Google Play safe.

## 1. App Design Direction

The app should feel like a premium personal fitness utility: focused, calm, fast, and practical. The core experience is local workout planning, workout execution, nutrition logging, progress review, pulse measurement, and profile setup. The design should make those actions feel reliable and intentional without turning the app into a social, medical, AI, or subscription product.

Current UI context:

- The strongest existing direction is the dark training/stats/profile style using `bgMain`, `surfaceCard`, `strokeSubtle`, `trainingAction`, and `trainingStatus`.
- The weakest areas are splash, auth/onboarding, barcode scan, legacy fragments, inconsistent strings, duplicated palettes, and random gradient/card treatments.
- The app currently has login/register/Firebase paths and OpenFoodFacts scanning. The redesign direction should remove account-first UX, tracking, analytics claims, external dependency messaging, and anything that requires cloud sync.

Target visual style:

- Dark premium utility UI, not playful and not neon-heavy.
- Deep neutral background, raised dark surfaces, subtle borders, one confident blue primary color, one restrained green success color, and warm amber only for warnings or calorie progress.
- Minimal gradients. Use solid surfaces with borders. Allow a very subtle top-to-bottom surface tint only where it improves hierarchy.
- Dense enough for repeated use, but with generous readable spacing around primary actions.
- Icons should be simple line icons, consistent stroke weight, and not hand-drawn unless the existing custom bottom nav is kept and simplified.

Mood:

- Calm, controlled, capable.
- The user should feel that the app is a private training dashboard, not a template, game, marketplace, or medical monitor.
- Opening the app should quickly answer: What is planned today? What can I do next? How am I progressing?

Design simplicity:

- One clear primary action per screen.
- Secondary actions should be smaller, tonal, or text-based.
- No oversized decorative artwork.
- No login wall, no marketing hero, no fake personalization, no motivational clutter.

## 2. Design System

### Color Palette

Consolidate the current palette into one small token set. Replace duplicated colors such as `bg_primary`, `bgMain`, `md_theme_background`, `surfaceCard`, `bg_surface`, `Purple_Plum`, and older light colors with clear design tokens.

Recommended colors:

- Primary color: `#38BDF8` (`color_primary`) - clean cyan blue for primary actions, selected nav state, active controls, and important links.
- Primary pressed: `#0EA5E9` (`color_primary_pressed`) - pressed/active button state.
- Primary container: `#123044` (`color_primary_container`) - subtle background for selected chips or icon buttons.
- Secondary color: `#34D399` (`color_secondary`) - success, completed sets, saved states, workout completion.
- Accent color: `#F59E0B` (`color_accent`) - warnings, calorie remaining, warm-up markers, attention states.
- App background: `#0F1117` (`color_bg`) - main full-screen background.
- Background elevated band: `#141824` (`color_bg_elevated`) - optional top panels or bottom nav haze.
- Surface/card: `#181D29` (`color_surface`) - cards, sheets, grouped settings panels.
- Surface raised: `#202636` (`color_surface_raised`) - active panels, input backgrounds, selected tabs.
- Surface soft: `#121722` (`color_surface_soft`) - nested panels and disabled controls.
- Stroke subtle: `#2A3242` (`color_stroke`) - card borders and separators.
- Stroke strong: `#3A465C` (`color_stroke_strong`) - focused inputs and active outlines.
- Text primary: `#F4F7FB` (`color_text_primary`) - titles and important values.
- Text secondary: `#A8B2C4` (`color_text_secondary`) - labels, subtitles, helper text.
- Text disabled: `#667085` (`color_text_disabled`) - disabled controls and inactive hints.
- On primary: `#03141F` (`color_on_primary`) - text/icons on cyan primary buttons.
- Error: `#F87171` (`color_error`) - validation and destructive actions.
- Success: `#34D399` (`color_success`) - completed, saved, positive state.
- Warning: `#F59E0B` (`color_warning`) - caution, missing setup, calorie attention.

Rules:

- Do not use purple as the dominant identity color. Existing purple-heavy values should be retired.
- Do not keep multiple names for the same purpose. One token per role.
- Do not use random gradients for core components. Existing `grad_accent_round_24.xml`, `grad_emerald_round_16.xml`, `gradients.xml`, and `gradients_past.xml` should be replaced or limited to subtle progress accents only.

### Corner Radius Rules

- Full-screen panels: no radius.
- Standard cards: `20dp`.
- Dense list rows: `16dp`.
- Buttons: `16dp` for rectangular actions, `28dp` only for pill-style primary bottom actions.
- Input fields: `16dp`.
- Bottom sheets: top corners `28dp`.
- Bottom navigation container: `28dp` or full pill if height remains near `72dp`.
- Avoid inconsistent `22dp`, `24dp`, and `28dp` mixing unless the component has a clear size reason.

### Spacing System

Use reusable dimensions in `res/values/dimens.xml`:

- `space_2`: `2dp`
- `space_4`: `4dp`
- `space_8`: `8dp`
- `space_12`: `12dp`
- `space_16`: `16dp`
- `space_20`: `20dp`
- `space_24`: `24dp`
- `space_32`: `32dp`
- `space_screen_horizontal`: `16dp`
- `space_screen_top`: `20dp` plus status bar inset
- `space_bottom_nav_clearance`: dynamic, from nav bar inset + bottom nav height + `24dp`

Rules:

- Screen horizontal padding: `16dp` on phones, `24dp` on wide screens if a width qualifier is added later.
- Card inner padding: `16dp` for normal cards, `18dp` for summary cards, `14dp` for dense list rows.
- Between cards: `12dp` to `16dp`.
- Section title to first item: `10dp`.
- Header title to subtitle: `4dp` to `6dp`.
- Bottom primary action: pinned above navigation/inset when it is the only critical action.

### Elevation and Shadow Rules

- Prefer `cardElevation="0dp"` with a `1dp` subtle stroke for premium dark UI.
- Use real elevation sparingly: `2dp` only for bottom sheets, bottom navigation, or floating controls.
- Do not use heavy shadows or glow effects.
- Remove "glass" effects if they reduce text contrast. Existing bottom nav blur can remain only if performance and readability are stable.

### Icon Style

- Use simple line icons with `24dp` viewport, `1.75dp` to `2dp` stroke feel, rounded caps, and no filled cartoon shapes.
- Keep icons monochrome in normal UI: primary, secondary, text secondary, or error.
- Current custom bottom nav icons can stay if simplified, but their morph animation should be toned down.
- Replace text-only back arrows like `<` with vector icons (`ic_arrow_back_24`).
- Avoid broken or unclear icons in exercise pose placeholders. If exercise illustrations remain, make them intentionally simple and consistent.

### Button Styles

Primary button:

- Height: `52dp` to `56dp`.
- Background: `color_primary`.
- Text/icon: `color_on_primary`.
- Radius: `26dp` for bottom CTA, `16dp` to `20dp` elsewhere.
- Text: 14sp, medium/bold, no all caps.
- Use for one main action per screen: Start workout, Save meal, Continue, Save settings.

Secondary button:

- Height: `44dp` to `52dp`.
- Background: `color_primary_container` or `color_surface_raised`.
- Stroke: `color_stroke`.
- Text/icon: `color_primary` or `color_text_primary`.
- Use for Add set, Edit goals, Measure later, Add manually.

Tertiary/text action:

- Transparent background.
- Text: `color_text_secondary` or `color_primary`.
- Use for Cancel, Skip, Back to today, clear filters.

Destructive action:

- Avoid large red filled buttons unless the whole action is destructive.
- Use `color_error` text/icon on neutral surface for delete/clear.

### Card Styles

Standard card:

- Background: `color_surface`.
- Stroke: `color_stroke`, `1dp`.
- Radius: `20dp`.
- Elevation: `0dp`.
- Padding: `16dp`.

Summary card:

- Same as standard, but can use `color_surface_raised` for top priority dashboard cards.
- Large numeric value at top, details below.

List card:

- Radius: `16dp`.
- Padding: `14dp`.
- Height should wrap content but remain visually stable.
- Use clear leading status/icon and trailing affordance only when tappable.

Bottom sheet card:

- Background: `color_surface`.
- Top radius: `28dp`.
- Handle: `42dp x 4dp`, `color_stroke_strong`.
- Primary action pinned at the bottom if the sheet is interactive.

### Input Field Styles

- Use `TextInputLayout.OutlinedBox` consistently.
- Background: `color_surface_soft`.
- Stroke default: `color_stroke`.
- Stroke focused: `color_primary`.
- Error: `color_error`.
- Corner radius: `16dp`.
- Text: `color_text_primary`, 15sp.
- Hint/helper: `color_text_secondary`, 12sp to 13sp.
- Numeric inputs should use suffixes such as `kg`, `cm`, `g`, and `kcal`.
- Avoid three tiny numeric fields in one row on narrow screens unless labels remain readable.

## 3. Typography

Use the default Android/Material font stack. Do not introduce external font files unless there is a clear product reason.

Main title:

- Size: `30sp` to `32sp`.
- Weight: bold.
- Color: `color_text_primary`.
- Line height: approximately `36sp` to `40sp`.
- Use once at the top of main tabs: Home, Progress, Nutrition, Profile.

Flow title:

- Size: `28sp` to `32sp`.
- Weight: bold.
- Use in Prepare workout, Training, Finish, Pulse, Settings.

Section title:

- Size: `17sp` to `18sp`.
- Weight: bold.
- Color: `color_text_primary`.
- Use for grouped content: Today's plan, Performance trends, Focus areas.

Card title:

- Size: `15sp` to `16sp`.
- Weight: bold.
- Color: `color_text_primary`.

Body text:

- Size: `14sp` to `15sp`.
- Weight: regular.
- Color: `color_text_secondary` unless primary content.
- Line spacing: `2dp` to `3dp`.

Caption/helper text:

- Size: `12sp` to `13sp`.
- Color: `color_text_secondary`.
- Use for meta, units, helper explanations, and small labels.

Metric/value text:

- Large value: `28sp` to `36sp`.
- Medium value: `20sp` to `24sp`.
- Weight: bold.
- Keep labels smaller and subdued.

Button text:

- Size: `14sp`.
- Weight: bold or medium.
- No all caps.
- Letter spacing: `0`.

## 4. Screen-by-Screen Redesign Plan

### Splash Screen

Current state:

- `activity_splash.xml` and `fragment_splash.xml` are duplicated.
- Shows launcher icon, large progress spinner, and malformed `Loadingâ€¦` text.
- Splash seeds local exercise data and routes to auth or home.

Target layout:

- Full-screen `FrameLayout` with `color_bg`.
- Centered app mark at `72dp`, app name below, optional small progress indicator below.
- If loading text is kept, use `Loading...` from `strings.xml`, 13sp, `color_text_secondary`.
- No large spinner unless initialization takes noticeable time.
- Use Android 12+ splash theme where possible, then transition into this lightweight in-app splash only if seeding is still needed.

Visual hierarchy:

- App mark first, app name second, quiet status third.
- Do not show raw technical loading or database messages.

Spacing:

- Center group vertically.
- Logo to title: `14dp`.
- Title to status: `8dp`.

Animation ideas:

- Fade logo from alpha `0` to `1`.
- Slight scale from `0.96` to `1`.
- Duration `220ms` to `320ms`.

Remove or simplify:

- Remove duplicate `fragment_splash.xml` if unused.
- Replace malformed text.
- Do not route through login unless local-only onboarding requires setup.

### Onboarding Screens

Current state:

- `fragment_onboarding.xml` hosts a `ViewPager2`.
- `fragment_onboardingone.xml` and `fragment_onboardingtwo.xml` are only a full-screen `WaveView`.
- `fragment_onboardingthree.xml` is empty.
- There are no visible controls, page indicators, skip, or clear next action.

Target layout:

- Keep onboarding optional and local-only.
- Use 2 to 3 concise pages maximum:
  - Plan workouts.
  - Track meals.
  - Review progress privately.
- Each page should have a simple icon/illustration panel, title, one-sentence body, page indicator, and bottom CTA.
- Final CTA: `Start` or `Continue`.
- Secondary action: `Skip` if onboarding is not required.

Visual hierarchy:

- Icon or simple product preview near top.
- Title 28sp.
- Body 14sp.
- Bottom fixed CTA above gesture/nav inset.

Spacing:

- Horizontal padding `24dp`.
- Top safe inset plus `32dp`.
- CTA bottom inset plus `20dp`.

Animation ideas:

- Page content fade/slide `180ms`.
- Page indicator crossfade.

Remove or simplify:

- Remove full-screen `WaveView` as the only content.
- Do not add login, account benefits, cloud sync, or social claims.
- Do not ask for permissions in onboarding.

### Auth/Login/Register Screens

Current state:

- `AuthActivity`, `LoginFragment`, and `RegisterFragment` exist.
- Uses Firebase Auth, Google Sign-In button, and a cloud account flow.
- This conflicts with the target local-first, no login, no tracking, no cloud sync design.

Target plan:

- Remove account-first screens from the final UX.
- If a setup step is needed, convert it into local profile setup inside the app: name optional, age/height/weight optional, training days optional.
- Do not show Google Sign-In, email/password, "Create account", or account errors.

Implementation note for later:

- Navigation should start from optional onboarding to `HomeActivity`.
- Profile settings should contain local user fields only.

### Main Home Screen

Current state:

- `fragment_home.xml` uses custom `CalendarView`, `view_today_workout`, recommended exercises list, and a rest tips panel.
- Main card currently uses `grad_accent_round_24.xml` and mixed old colors (`text_primary`, `bg_primary`).
- Bottom nav is a custom blurred/morphing component.

Target layout:

- Top header: "Today" or day/date, with a compact calendar strip below.
- Main card: Today's workout state.
  - Planned day: workout/focus name, exercise count, estimated sets, primary `Start workout`.
  - Rest day: recovery message, 2 to 3 rest tips, secondary `Edit weekly plan`.
  - Not set up: clear empty state, primary `Set weekly plan`.
- Recommended exercise list: compact cards with title, category, planned set count, and completion state.
- Keep content scrollable with bottom padding for the floating nav.

Visual hierarchy:

- Today's workout card should be the strongest item.
- Calendar should be useful but not visually heavier than the current workout state.
- Recommended list comes after the primary action.

Spacing:

- Screen padding `16dp`.
- Calendar to main card `16dp`.
- Main card to list `16dp`.
- List item gap `12dp`.

Button placement:

- `Start workout` inside or at bottom of today's card.
- `Set weekly plan` in empty/rest setup state.

Card behavior:

- Tapping workout card can open prepare screen.
- Completed exercises should show a subtle left success bar or check icon, not a bright gradient.

Animation ideas:

- Today card fades/slides in `220ms`.
- Exercise cards stagger by `35ms`, max total `240ms`.

Remove or simplify:

- Replace gradient card background with solid surface and subtle border.
- Avoid rest tips taking over the whole screen unless no workout is planned.
- Avoid confusing duplicate routes to profile/settings from home.

### Prepare Workout Screen

Current state:

- `fragment_prepare_train.xml` is already close to target: title, overview metrics, stepper, bottom `Start workout`.

Target layout:

- Keep the structure.
- Apply standardized colors, radii, typography, and safe insets.
- Header row: back icon, small kicker "Workout flow".
- Overview card: exercises, sets, stages/readiness.
- Stepper: Plan, Warm up, Execute, with consistent icon/status.
- Bottom CTA pinned above navigation bar inset.

Visual hierarchy:

- Title and CTA should dominate.
- Metrics should support confidence before starting.

Spacing:

- Top safe inset plus `20dp`.
- Header to title `10dp`.
- Title to subtitle `8dp`.
- Subtitle to overview `24dp`.

Animation ideas:

- Stepper items fade in from `8dp` down.
- CTA appears with screen content, no bounce.

Remove or simplify:

- Avoid overexplaining the timer.
- Replace any text back control with icon button.

### Active Training Screen

Current state:

- `fragment_training.xml` has timer, play/pause/stop image buttons, progress card, and exercise list.
- Icon buttons are transparent with inconsistent button affordance.

Target layout:

- Fixed top session header with timer.
- Timer: large 34sp to 36sp, left aligned.
- Play/pause and finish controls should be visible icon buttons with circular tonal backgrounds.
- Progress card below timer with set completion bar.
- Exercise list cards below, each showing exercise name, set summary, completion state, and drag/action affordance if needed.

Visual hierarchy:

- Timer and finish action are primary during session.
- Progress card is secondary.
- Exercise list is interactive work area.

Spacing:

- Header padding `20dp`.
- Timer controls gap `10dp` to `12dp`.
- List bottom padding must account for nav/insets if bottom nav is visible, or bottom nav should hide on active workout.

Button placement:

- Back button top-left.
- Pause/resume and finish top-right.
- Consider hiding bottom navigation during active workout to avoid accidental tab switching.

Card behavior:

- Exercise card tap opens set builder bottom sheet.
- Completed exercise state: success bar or check icon, not large color shift.

Animation ideas:

- Progress bar animates on set completion.
- Exercise completion crossfades state `160ms`.

Remove or simplify:

- Avoid transparent icon-only buttons without visible touch target.
- Reduce morphing/nav animation while in active workout.

### Exercise Set Bottom Sheet

Current state:

- `bs_exercise_actions.xml` has title, info button, summary metrics, set rows, add/delete/done controls.
- This is a useful pattern and should be kept.

Target layout:

- Bottom sheet with top handle, exercise name, muscle group/category, info icon.
- Summary metrics in three compact cells.
- Editable set rows with clear labels: Set, Reps, Weight.
- Footer controls: delete last set, add set, done.

Visual hierarchy:

- Exercise name first.
- Editable rows second.
- Done action should be most prominent.

Spacing:

- Sheet margins `12dp` only if using card-in-sheet style; otherwise full-width with top radius.
- Header to metrics `12dp`.
- Metrics to table `12dp`.

Animation ideas:

- Sheet slide is enough.
- Added set row fades in `140ms`.

Remove or simplify:

- Avoid cramped rows on small devices; use stable row height and numeric input widths.
- Keep delete button clearly destructive but not alarming.

### Exercise Info Bottom Sheet

Current state:

- `bs_exercise_info.xml` shows start/finish pose placeholders and exercise text.

Target layout:

- Keep bottom sheet pattern.
- Use consistent simple exercise figure icons if actual illustrations are unavailable.
- Structure: title, category/equipment, two pose panels, setup, execution, cues, common mistakes.

Visual hierarchy:

- Exercise name and category first.
- Visual pose panels second.
- Text instructions grouped into scannable blocks.

Remove or simplify:

- Avoid fake medical/safety guarantees.
- Do not overload with long paragraphs.

### Finish / Result Screen

Current state:

- `fragment_finish.xml` asks "How did it feel?", four mood buttons, then pulse check card and Continue.

Target layout:

- Keep as the workout result screen.
- Add a compact session summary at top if data is available: duration, completed sets, exercises.
- Mood selector should use four equal cards/buttons with optional small icons.
- Continue CTA: "Continue to pulse" or "Save session" depending on flow.
- Secondary action: "Skip pulse" if pulse measurement is optional.

Visual hierarchy:

- Completion confirmation first.
- Session summary second.
- Mood selection third.
- Continue action bottom.

Spacing:

- Mood grid gap `12dp`.
- Summary card to mood grid `20dp`.
- CTA pinned bottom.

Animation ideas:

- Result summary reveal from alpha `0` to `1`.
- Mood selection should animate border/background change only.

Remove or simplify:

- Do not imply pulse is required or medical-grade.
- Avoid "Peak" if it feels exaggerated; use "Great" or "Strong".

### Pulse Measurement Screen

Current state:

- `fragment_pulse.xml` uses camera `TextureView`, Lottie heart animation, metrics, and Measure/Save buttons.
- Requires camera permission.

Target layout:

- Keep pulse as optional recovery metric, not health diagnosis.
- Header: "Measure pulse" with helper text that camera is used only during measurement.
- Measurement card: camera preview circle/square, status text, BPM result, min/avg/max metrics.
- Actions: `Measure` primary, `Save` secondary after result, `Skip` or back available.

Visual hierarchy:

- Camera/measurement state first.
- BPM result second.
- Min/avg/max metrics third.

Spacing:

- Camera frame max width `260dp`.
- Result to helper `8dp`.
- Metrics gap `8dp`.

Animation ideas:

- Heart Lottie can remain if subtle and not childish.
- Use pulse waveform or result count-up only when measuring.

Remove or simplify:

- No medical claims.
- No "accurate heart monitor" wording.
- Request camera permission only on Measure tap, not app launch.
- If permission denied, show a clear empty/permission state with `Measure manually later`.

### Nutrition Screen

Current state:

- `fragment_prepare_meal.xml` is a complete nutrition tracker with calories/macros summary, scan/add actions, manual form, today/history segmented control, empty state, goals sheet.
- `fragment_meal.xml` is a raw camera barcode scanner.
- Current code calls OpenFoodFacts, which conflicts with the no external API target.

Target layout:

- Keep `fragment_prepare_meal.xml` as the main Nutrition tab.
- Remove or disable external barcode lookup in the target redesign unless an offline local lookup exists.
- Primary actions: Add manually, Edit goals.
- If barcode scanning remains, label it as local scan only and do not call external APIs. Otherwise remove `Scan product` from the final UI.

Visual hierarchy:

- Top title and date pill.
- Calories summary card.
- Macro row/progress.
- Actions row.
- Today/history list.
- Empty state.

Spacing:

- Title top padding `20dp` plus safe inset.
- Summary card top `14dp`.
- Actions top `14dp`.
- Segment top `18dp`.

Button placement:

- `Add manually` should be the primary nutrition action.
- `Edit goals` should stay inside the summary card as a small tonal action.

Card behavior:

- Add meal form expands inline with fade/slide.
- Today/history cards should be list rows with delete affordance.

Animation ideas:

- Add meal card slide/fade is already good; standardize duration to `200ms`.
- Empty state icon soft fade.

Remove or simplify:

- Remove raw scanner screen from primary nav.
- Remove external product lookup dependency from user-facing design.
- Avoid nutrition advice claims; this is logging, not diet planning.

### Nutrition Goals Bottom Sheet

Current state:

- `modal_nutrition_goals.xml` is simple and useful.

Target layout:

- Keep the sheet.
- Use four fields: calories, protein, fat, carbs.
- Buttons: Cancel text/tonal, Save primary.
- Validation should be clear and nonjudgmental.

Remove or simplify:

- Do not recommend targets as medical or personalized advice.
- Defaults can exist, but present them as editable defaults.

### Stats / Progress Screen

Current state:

- `fragment_stats.xml` has Progress title, range toggle, metric grid, line charts, bar chart, insights, and workout feeling.
- It uses MPAndroidChart and local data.

Target layout:

- Keep this as the Progress tab.
- Top range segmented control remains.
- Summary metric grid should be visually consistent and readable.
- Charts should use restrained line colors with minimal gridlines.
- Empty chart states should use the standard empty-state component.

Visual hierarchy:

- Summary grid first.
- Trends second.
- Strength balance third.
- Insights/recovery last.

Spacing:

- Range toggle top `18dp`.
- Grid gap `10dp`.
- Chart card gap `14dp`.

Animation ideas:

- Chart data fade-in `220ms`.
- Range change crossfade, not aggressive redraw animation.

Remove or simplify:

- Avoid too many chart colors at once.
- Rename anything that sounds like medical recovery analysis if it is just mood/pulse data.
- Keep insights factual: longest session, best day, streak, weight trend.

### Profile Screen

Current state:

- `fragment_profile.xml` has profile card, avatar, streak metrics, and settings rows.

Target layout:

- Keep profile as local settings and setup.
- Header: "Profile", subtitle "Body metrics and weekly training setup".
- Profile summary card: optional name, body metrics summary, current/best streak.
- Settings rows: Personal details, Training days, Training plan, Weight.
- Add About/Privacy row only if implemented locally as static information.

Visual hierarchy:

- Profile summary first.
- Setup/settings rows second.

Spacing:

- Header top `20dp` plus safe inset.
- Summary card top `18dp`.
- Settings label top `22dp`.
- Row gap `10dp`.

Card behavior:

- Settings rows should have icon, title, subtitle/current value, chevron.
- Avatar should not imply account upload unless that is implemented locally.

Remove or simplify:

- Remove account/cloud language.
- Do not show login/logout unless accounts remain, which the redesign should avoid.

### Profile Settings Screen

Current state:

- `fragment_profile_settings.xml` has tabs for Details, Days, Plan, Weight.
- Back button is a text `<`.
- Many clickable controls are `TextView`s with custom backgrounds.

Target layout:

- Keep section tabs but convert styling to consistent segmented tabs/chips.
- Use icon back button.
- Details section: name optional, age, height, gender toggle.
- Days section: 7 day chips with clear selected state.
- Plan section: preview and button to open editor.
- Weight section: large current value, stepper, numeric input, slider.

Visual hierarchy:

- Header with title and subtitle.
- Tabs.
- Active section panel.
- Save action inside the active section.

Spacing:

- Header to tabs `18dp`.
- Tabs to panel `14dp`.
- Panel padding `16dp`.

Animation ideas:

- Tab switch crossfade/slide `160ms`.

Remove or simplify:

- Replace text back arrow with vector icon.
- Avoid keeping multiple active sections in one `FrameLayout` if it causes accessibility issues.
- Keep controls readable on narrow screens.

### Training Plan Editor Screen

Current state:

- `fragment_training_plan_editor.xml` has workout days list, active day panel, assigned types scroller, focus areas list, and empty state.

Target layout:

- Keep as a focused plan editor.
- Header: back, title, save state.
- Empty state: choose training days first, with button.
- Editor: horizontal day selector, active day card, focus area chips/list.
- Auto-save should be clearly indicated but not noisy.

Visual hierarchy:

- Selected day and current focus summary first.
- Available focus areas second.
- Clear action secondary.

Spacing:

- Day selector height `56dp` to `64dp`.
- Panels gap `16dp`.
- Chip gap `8dp`.

Animation ideas:

- Save state text crossfade: Saving... to Saved.
- Focus chip selected state animates background/border only.

Remove or simplify:

- Do not use drag/drop if tap-to-add already solves the flow.
- Keep focus category labels simple and consistent.

### Legacy Training Sets Fragment

Current state:

- `fragment_training_sets.xml` appears unfinished with malformed Ukrainian text, a vertical container, and add icon.

Target plan:

- Remove from active navigation if unused.
- If kept, redesign it to match the Training Plan Editor or merge functionality into the editor.

Remove or simplify:

- Fix all malformed text resources.
- Do not leave empty/legacy fragments reachable.

### Empty States

Use one reusable empty-state pattern across Home, Nutrition, Stats, Plan Editor, and permission states:

- Container: standard card, centered content.
- Icon: `42dp` to `48dp`, simple line icon in `color_primary`.
- Title: 16sp to 18sp bold.
- Message: 13sp secondary, max two lines where possible.
- Optional button: one clear next action.

Examples:

- Home: "No workout planned" / "Choose training days to build today's plan." / `Set weekly plan`.
- Nutrition: "No meals logged today" / "Add your first meal to start tracking." / `Add meal`.
- Stats: "Progress data is waiting" / "Complete workouts to fill this chart."
- Pulse permission: "Camera permission needed" / "Pulse measurement uses the camera only while measuring." / `Allow camera`.

### Error States

Rules:

- Use inline validation for forms.
- Use a Snackbar or small error card for save/load errors.
- Do not use raw exception text.
- Do not use alarming full-screen errors unless the screen cannot work.

Examples:

- Meal validation: "Enter calories" or "Required".
- Camera denied: "Camera access is needed to measure pulse. You can skip this step."
- Plan empty: "Choose training days first."

## 5. Navigation UX

Current navigation context:

- `home_graph.xml` is the main graph with Home, Stats, Meal/PrepareMeal, Profile, Settings, Plan Editor, Prepare, Training, Finish, Pulse.
- `nav_graph.xml` is auth flow and includes an unrelated `homeFragment`.
- `home_tab_graph.xml` and `train_graph.xml` overlap with `home_graph.xml`.
- Bottom navigation maps to Home, Stats, `prepareMealFragment`, and Profile.

Target navigation:

- Bottom tabs: Home, Progress, Nutrition, Profile.
- Top-level tabs should always be one tap away from the bottom nav.
- Deep task flows:
  - Home -> Prepare workout -> Active workout -> Finish -> optional Pulse -> Progress or Home.
  - Profile -> Profile settings -> Training plan editor.
  - Nutrition -> Add meal inline or goals bottom sheet.
- Auth should not be a top-level flow in the target redesign.

Back behavior:

- Top-level tab back should exit app from Home or return to previous selected tab only if a tab history system is intentionally implemented.
- Prepare workout back returns to Home.
- Active workout back should ask for confirmation only if a session is running and data could be lost.
- Finish back should not accidentally resume an already completed workout; route to Home or previous session summary.
- Pulse back returns to Finish or Home depending on how it was opened.
- Settings/editor back returns to Profile or Profile Settings respectively.
- Bottom sheets dismiss on back before leaving the screen.

What should be one tap away:

- Start today's workout from Home.
- Add meal from Nutrition.
- View progress from bottom nav.
- Edit weekly plan from Home rest/setup state and Profile.
- Save/complete active workout action during Training.

Avoid confusing flows:

- Remove duplicate graph definitions unless they are actively needed.
- Do not navigate Nutrition scan through `navMeal` if the main tab destination is `prepareMealFragment`; make scanner a clearly named destination only if kept.
- Do not leave bottom nav visible on screens where accidental tab switching is risky, especially Active Training, Finish, Pulse, and full-screen scanner.
- Use consistent destination names: `nutritionFragment`, `scannerFragment`, `profileSettingsFragment`, `trainingPlanEditorFragment`.

## 6. Animations and Microinteractions

Animations should be subtle, short, and functional.

Splash entrance:

- Logo/title alpha `0 -> 1`, scale `0.96 -> 1`.
- Duration `220ms` to `320ms`.
- No looping animation except a tiny progress indicator if initialization is slow.

Card fade/slide:

- Screen content alpha `0 -> 1`, translationY `12dp -> 0`.
- Duration `200ms` to `280ms`.
- Stagger list items only lightly, max `240ms` total.

Button press feedback:

- Use Material ripple.
- Optional scale `1 -> 0.98 -> 1` for primary save/start actions only.
- Duration `80ms` down, `120ms` up.

Result screen reveal:

- Summary metrics fade in.
- Mood selected state changes background/stroke.
- Avoid confetti, fireworks, or excessive celebration.

Empty state animation:

- Icon alpha/scale entrance once.
- No infinite loops unless extremely subtle and necessary.

Bottom nav:

- Existing morphing bottom nav is distinctive but too animated for a utility app if it distracts.
- Reduce animation duration to around `180ms` to `220ms`.
- Avoid exploding icon parts or travel dots if they read as novelty.

Performance:

- Animations must not block RecyclerView scrolling, camera preview, chart rendering, or workout timer updates.

## 7. Android XML Implementation Notes

Likely files to change:

- `app/src/main/res/values/colors.xml` - consolidate color tokens.
- `app/src/main/res/values/dimens.xml` - expand reusable spacing/radius tokens.
- `app/src/main/res/values/themes.xml` and `values-night/themes.xml` - define one dark Material3 no-action-bar app theme.
- `app/src/main/res/values/strings.xml` - fix malformed strings and move hardcoded text into resources.
- `app/src/main/res/drawable/` - replace old gradients and duplicate backgrounds with reusable shape drawables.
- `app/src/main/res/layout/activity_splash.xml`
- `app/src/main/res/layout/fragment_onboarding*.xml`
- `app/src/main/res/layout/fragment_home.xml`
- `app/src/main/res/layout/view_today_workout.xml`
- `app/src/main/res/layout/fragment_prepare_train.xml`
- `app/src/main/res/layout/fragment_training.xml`
- `app/src/main/res/layout/fragment_finish.xml`
- `app/src/main/res/layout/fragment_pulse.xml`
- `app/src/main/res/layout/fragment_prepare_meal.xml`
- `app/src/main/res/layout/fragment_meal.xml` if scanner is kept.
- `app/src/main/res/layout/fragment_stats.xml`
- `app/src/main/res/layout/fragment_profile.xml`
- `app/src/main/res/layout/fragment_profile_settings.xml`
- `app/src/main/res/layout/fragment_training_plan_editor.xml`
- Bottom sheet layouts: `bs_exercise_actions.xml`, `bs_exercise_info.xml`, `modal_nutrition_goals.xml`.
- Navigation graphs: `home_graph.xml`, `nav_graph.xml`, `home_tab_graph.xml`, `train_graph.xml`.
- Manifest and Gradle for permissions/dependencies cleanup in a later implementation task.

Drawable organization:

- `bg_app_surface.xml` - solid surface background.
- `bg_card_standard.xml` - standard card shape.
- `bg_card_selected.xml` - selected/active card.
- `bg_button_primary.xml` - primary button.
- `bg_button_secondary.xml` - tonal button.
- `bg_icon_button.xml` - circular icon button.
- `bg_input_field.xml` if not fully controlled by TextInputLayout style.
- `bg_bottom_nav.xml` - bottom nav container.
- `bg_chip.xml`, `bg_chip_selected.xml`, or selector XML for chips.
- `bg_empty_icon.xml` - reusable empty state icon background.
- `progress_*` drawables for macro/training progress bars.

Color naming:

- Prefer role names, not visual names: `color_primary`, not `trainingAction`; `color_surface`, not `surfaceCard`.
- Keep old names temporarily only during migration if needed, then remove unused tokens.
- Avoid duplicate aliases unless they are deliberate compatibility shims.

Reusable XML backgrounds:

- Use solid colors and strokes.
- Avoid hand-copying the same corner/stroke values into dozens of files.
- Prefer selectors for selected/pressed states.
- Keep progress drawables simple and readable.

Edge-to-edge support:

- `BaseActivity` already calls `enableEdgeToEdge()` and applies system bar insets to the root.
- `HomeActivity` adds top padding to root, bottom nav margin, and bottom padding to scroll targets.
- Standardize this:
  - Activity root handles status/nav bars.
  - Fragment content should not add duplicate top padding unless it owns full-screen content.
  - Scroll containers must have `clipToPadding="false"`.
  - Bottom CTAs must include navigation bar inset.
  - Camera and scanner screens need explicit safe-area overlays for controls.
- Test on gesture navigation, 3-button navigation, small screens, and tall screens.

Avoid hardcoded dimensions:

- Replace repeated `16dp`, `18dp`, `20dp`, `22dp`, `24dp`, `28dp`, `32dp`, `52dp`, `56dp` with dimension resources where practical.
- Keep one-off component-specific sizes only when they are genuinely unique, such as camera preview max width.

Strings:

- Move hardcoded text out of layouts and Kotlin where practical.
- Fix encoding issues in `strings.xml` and layouts.
- Remove unused or malformed Ukrainian strings unless localization is intentionally restored with correct UTF-8.
- Use neutral wording: "Track", "Log", "Measure", "Save", "Progress".

Privacy and dependency implementation notes:

- Remove Firebase Analytics from target implementation.
- Remove account login and Google Sign-In unless the product requirement changes.
- Remove OpenFoodFacts external lookup for the no-external-API target.
- Keep Room/local preferences for local data.
- Keep Camera permission only if pulse measurement or local scanner remains. Request at the moment of use.
- Keep foreground service and notification permissions only if the workout timer truly runs in the background and the user starts it explicitly.

## 8. Assets and Icons

App icon direction:

- The current app name is `My Application` and package is `com.gymshark`. The final design should use a real neutral app name and icon direction before release.
- App icon should be a simple fitness utility mark, such as a clean abstract pulse/training line or compact calendar/check mark.
- Use a dark background with primary cyan accent.
- Avoid brand names or marks that imply association with existing companies.
- Avoid childish dumbbell cartoons, neon flames, or aggressive bodybuilding imagery.

Main feature icons:

- Home: simple home/calendar mark.
- Progress: bar or line chart.
- Nutrition: plate or fork/leaf, but not diet-medical.
- Profile: person outline.
- Workout start: play icon.
- Finish workout: check icon.
- Add meal/add set: plus icon.
- Edit goals/settings: sliders or edit icon.
- Back: arrow back.
- Info: info outline.
- Delete: trash icon.

Empty state icons:

- No workout: calendar plus.
- No meals: bowl/plate plus.
- No stats: chart line.
- Permission needed: camera outline.
- No training days: calendar days.

Result icons:

- Workout complete: check circle.
- Mood states: simple face/energy icons only if consistent; text-only chips are acceptable.
- Pulse: heart/pulse line, not medical cross.

Icon color rules:

- Primary icon actions: `color_primary`.
- Completed/success: `color_success`.
- Warning/setup needed: `color_warning`.
- Disabled/inactive: `color_text_disabled`.
- Destructive: `color_error`.

Asset rules:

- Use vector drawables for icons.
- Keep Lottie only for pulse if it is subtle and optimized.
- Do not add large bitmap illustrations unless necessary.
- Do not use copyrighted or branded fitness imagery.

## 9. Google Play Safety

The redesign should avoid risky claims and misleading UI:

- No misleading AI claims:
  - Do not say the app uses AI unless it actually does.
  - Do not claim intelligent personalization or automatic coaching.

- No medical promises:
  - Pulse measurement is an optional wellness metric, not a diagnostic tool.
  - Do not claim medical-grade heart rate accuracy.
  - Do not provide health warnings, disease detection, or recovery prescriptions.

- No financial/legal promises:
  - Not applicable, and none should be introduced.

- No adult/dangerous content:
  - Keep fitness content neutral and instructional.
  - Avoid extreme body transformation imagery or unsafe workout claims.

- No fake functionality:
  - Do not show account/cloud/social features if they are not implemented.
  - Do not show barcode product lookup if external APIs are removed and no local database exists.
  - Do not show "Saved to cloud", "AI plan", "coach", "premium", or "sync" language.

- No overpromising results:
  - Use wording like "Track progress", "Log workouts", "Review trends".
  - Avoid "guaranteed results", "burn fat fast", "perfect plan", or "medical recovery score".

- Permissions:
  - Camera permission must be clearly tied to pulse measurement or scanner use.
  - Notification/foreground service permission must be tied to active workout timer only.
  - No contacts, location, microphone, SMS, storage, or unrelated permissions.

- Tracking/privacy:
  - Remove analytics and tracking from the target implementation.
  - Keep data local unless a future requirement explicitly introduces sync with clear consent.
  - About/Privacy screen, if added, should state that workout/nutrition/profile data stays on device.

## 10. Final Implementation Checklist

Use this checklist for the next Codex implementation task.

- [ ] Confirm final app name and replace `My Application` with the chosen name.
- [ ] Consolidate `colors.xml` into the target design tokens.
- [ ] Expand `dimens.xml` with reusable spacing, radius, and component sizes.
- [ ] Update `themes.xml` and `values-night/themes.xml` to one consistent dark Material3 no-action-bar theme.
- [ ] Fix malformed strings and move hardcoded visible text into `strings.xml` where practical.
- [ ] Replace gradient-heavy backgrounds with reusable solid/stroked card and button drawables.
- [ ] Standardize primary, secondary, tertiary, icon, and destructive button styles.
- [ ] Standardize card, chip, input, bottom sheet, empty state, and progress styles.
- [ ] Redesign splash screen and remove duplicate unused splash layout if safe.
- [ ] Redesign onboarding into useful local-only pages with controls, or remove onboarding if not needed.
- [ ] Remove or bypass login/register UX for the local-first target.
- [ ] Remove Firebase Analytics and any tracking dependency from Gradle and app initialization.
- [ ] Remove Google Sign-In/account UI unless a later product requirement explicitly restores accounts.
- [ ] Clean up navigation graphs so there is one clear main graph and no duplicate train graphs unless required.
- [ ] Set bottom tabs to Home, Progress, Nutrition, Profile with consistent labels from strings.
- [ ] Decide whether bottom navigation is hidden during Active Training, Finish, Pulse, and Scanner.
- [ ] Redesign Home using calendar, today's workout/rest/setup card, and recommended exercises.
- [ ] Replace `view_today_workout.xml` gradient with standard premium card styling.
- [ ] Polish Prepare Workout screen with standardized tokens and safe CTA insets.
- [ ] Polish Active Training controls, timer, progress card, exercise cards, and completion states.
- [ ] Polish exercise action and info bottom sheets.
- [ ] Add session summary to Finish screen if data is available.
- [ ] Make pulse measurement optional and permission-safe; avoid medical-grade claims.
- [ ] Keep Nutrition as manual local logging first.
- [ ] Remove OpenFoodFacts/external lookup from target implementation, or remove product scanning UI if no local lookup exists.
- [ ] Polish Nutrition goals bottom sheet and validation messages.
- [ ] Polish Stats chart cards, empty states, range control, and chart colors.
- [ ] Polish Profile summary, settings rows, avatar, and streak metrics.
- [ ] Polish Profile Settings tabs/sections and replace text-arrow controls with vector icons.
- [ ] Polish Training Plan Editor empty/editor states, chips, day selector, and save state.
- [ ] Remove or merge unfinished legacy `fragment_training_sets.xml`.
- [ ] Create/replace vector icons for back, add, edit, delete, info, chart, meal, profile, workout, pulse, empty states.
- [ ] Update app launcher icon direction with a simple neutral fitness utility mark.
- [ ] Audit manifest permissions and remove anything not required by the final UI.
- [ ] Ensure camera permission is requested only at the moment of pulse measurement or local scan.
- [ ] Ensure foreground service/notification permissions are justified only by an active background workout timer.
- [ ] Verify edge-to-edge on API 35+ with gesture and 3-button navigation.
- [ ] Verify small screen layouts for text clipping, overlapping controls, and bottom nav/CTA collisions.
- [ ] Verify all RecyclerViews/ScrollViews have safe bottom padding and `clipToPadding="false"` where needed.
- [ ] Verify dark contrast for text, icons, buttons, fields, charts, disabled states, and error states.
- [ ] Run lint/build after implementation and fix UI/resource errors.
