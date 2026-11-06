# Repaw redesign progress

The user approved continuing through every screen sequentially, without a new
confirmation between screens. Preserve Kotlin/XML/ViewBinding, functionality,
View IDs and navigation. Implement and verify one screen before editing the next.
Stage 0 is already committed as `5f0ea94`; API levels remain compile/target 36,
min 26. Do not include the user's `.gitignore`, staged `.idea/deviceManager.xml`
or untracked `.agents/` changes in implementation commits.

## Sequence

| Iteration | Screen | Status |
| --- | --- | --- |
| 1 | Home and its private calendar/exercise rows | Implemented; assemble/lint passed, emulator light/dark, workout selection and 320dp/200% text stress checked |
| 2 | Prepare workout | Implemented; assemble/lint passed; Android 16 dark screenshot and warm-up navigation checked |
| 3 | Warm-up timer | Implemented; assemble/lint passed; Android 16 preset, start/pause, reset and completion checked |
| 4 | Active training and its rows | Implemented; assemble/lint passed; Android 16 pause, scrolling header and set sheet navigation checked |
| 5 | Set entry sheet | Implemented; assemble/lint passed; add/remove set and numeric keyboard checked on Android 16 |
| 6 | Exercise guide sheet | Implemented; assemble/lint passed; Android 16 illustration, full guide and close checked |
| 7 | Finish session | Implemented; assemble/lint passed; mood selection and Continue to pulse checked after fixing zero-width CTA |
| 8 | Pulse | Implemented; assemble/lint passed; permission prompt, camera measurement state and scroll to disabled Save checked; no synthetic pulse saved |
| 9 | Profile | Implemented; assemble/lint passed; theme toggle and personal settings navigation checked; compact layout confirmed in light theme |
| 10 | Profile settings | Implemented; assemble/lint passed; all three tabs rendered on Android 16, existing saved days preserved |
| 11 | Training plan editor | Implemented; assemble/lint passed; populated editor, selected rows and scrolling checked; stored focus preserved |
| 12 | Nutrition | Implemented; assemble/lint passed; summary, expanded form with 56dp fields, history/search checked |
| 13 | Nutrition goals sheet | Implemented; assemble/lint passed; keyboard scrolling verified after moving IME handling to dialog decor |
| 14 | Barcode scanner | Implemented; assemble/lint passed; camera preview and Back to nutrition checked; real barcode lookup/timeout remain untested |
| 15 | Progress | Implemented; assemble/lint passed; empty states and seven-point chart fixture checked in both themes on isolated Android 15; fixture database restored |
| 16 | Login | Implemented; assemble/lint passed; Android 15 isolated emulator empty validation, keyboard and register navigation checked; remote session on API 36 preserved |
| 17 | Register | Implemented; assemble/lint passed; isolated Android 15 validation and login navigation checked; Google button preserved, remote sign-in untested |
| 18 | Onboarding: Plan | Implemented; assemble/lint passed; Android 15 illustration, text and Next checked |
| 19 | Onboarding: Train | Implemented; assemble/lint passed; Android 15 text, artwork and Next checked |
| 20 | Onboarding: Progress | Implemented; assemble/lint passed; Android 15 Continue to login checked |
| 21 | Onboarding container | Implemented; assemble/lint passed; all three pages and finish-to-login checked; bottom space intentionally updated for processed pages |
| 22 | Splash | Implemented; assemble/lint passed; launch routing checked; 300ms app splash is mostly covered by OS splash in captures, delay preserved |
| 23 | Shared bottom navigation | Redesign reverted at user request; original translucent blur, icon morphing animation and sizing restored |
| 24 | Coach-mark tour | Implemented; assemble/lint passed; spotlight, text and Skip checked on Android 16; tour preference keys restored |
| 25 | Legacy Training Sets | Implemented; assemble/lint passed; inactive route retained, no new navigation added; runtime entry not present in current graph |

## Evidence and working notes

- Build with `JAVA_HOME=C:\Users\vlad\.jdks\openjdk-23.0.1` (the local JBR 17
  lacks jlink). No dependency upgrades or Compose migration.
- Emulator: `emulator-5554`, API 36, original 1280x2856 / 480dpi, font scale 1.0.
- Ignored local adb helper: `app/build/api36-audit/device_audit.py`. Capture names
  beginning `home-` contain this iteration's screenshots/XML. The helper now waits
  for a UI hierarchy before taking a screenshot, and uses `am start -W`.
- Home adds isolated `home_redesign_*` resources. Shared existing theme/colors
  are unchanged; screens not yet migrated retain their appearance.
- Home uses AppBarLayout/CoordinatorLayout with a virtualized RecyclerView and
  a separate NestedScrollView for recovery/empty content. The Activity continues
  to own system and bottom navigation insets; no Activity edits were made.
- Home fixes stale card rendering, moves setup before tips, retains all four
  existing tips, adds exercise accessibility remove/move actions, and restores
  selected dates. Calendar selection no longer depends on animation completion.
- Rapid window/font recreation exposed a Home calendar callback after binding
  destruction. Home now clears the custom View callbacks onDestroyView and
  guards rendering; the same stress sequence passed after the fix. The crash
  buffer still contains the historical pre-fix event at 11:39:40; do not confuse
  it with a new crash.
- Latest completed Home validation: assembleDebug/lintDebug successful;
  0 errors / 641 warnings. Additional warnings primarily identify old resources
  made unused by the redesign; they were not deleted while other screens await
  migration. Heading semantics use ViewCompat for API 26 support.
- OS window size and font scale were restored after stress tests. Theme was
  switched for screenshots; restore the original Light theme when finishing.

No complete-app redesign or untested state should be reported as finished.
Credentialed remote auth, actual pulse accuracy, barcode lookup and native 16 KB
compatibility limitations from Stage 0 remain separate from visual work.

## Integration validation

- All original XML View IDs were compared against HEAD and retained.
- 320dp width / 200% font testing exposed cramped metric columns. Prepare,
  Nutrition, Progress and Profile now independently stack their dense groups
  for this configuration. Each fix was built/linted and installed before the next.
- Only after the last screen was migrated, Theme.MyApplication's window background
  and semantic color roles were intentionally switched to the shared palette.
  This integrates system chrome/dialogs and fixes the light window background
  behind dark-screen status bars; no unprocessed active screen is affected.

## Final result

- All 25 planned iterations implemented. Legacy Training Sets is not reachable
  from the current navigation graph, so its runtime flow was not exercised.
- Final assembleDebug and lintDebug: BUILD SUCCESSFUL, zero errors / 753 warnings.
  The largest warning category is unused resources (339); old fallback resources
  were retained. Localization and pre-existing dependency/style warnings remain.
- Android 16: phone, 320dp / 200% text, and 1280dp landscape window checked.
  The Activity insets also account for side system bars/display cutouts.
- Android 15: auth/onboarding, keyboard scrolling at 320dp / 200%, populated
  duration/calorie/BPM/weight/strength charts in both themes checked.
- Test chart data existed only in the isolated API 35 AVD. Its original Room
  database and display/font/theme settings were restored, then that AVD stopped.
- Main API 36 device restored to 1280x2856, 480dpi, font 1.0, original auto-rotation,
  Light theme and Home. Camera denial test flags cleared; no fake workout saved.
- Original View IDs retained, navigation graphs and dependencies unchanged,
  whitespace check passed. The old pre-fix Home crash remains in logcat;
  no subsequent app crash was observed during the completed checks.
- Screenshots/hierarchies are local ignored artifacts under
  app/build/api36-audit/emulator-5554 and emulator-5556. Some early captures
  contain an OS splash or stale hierarchy; prefer final-* captures.
- Redesign changes remain in the working tree. The migration commit is still
  separate; unrelated user files were not staged, reverted or committed.
