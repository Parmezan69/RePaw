# Startup and exercise guides

Update 2026-11-07: splash now displays the active launcher icon, including pet variants,
with an application-icon fallback. See [3D atlas and splash verification](ATLAS_AND_SPLASH_VERIFICATION.md)
for the latest device checks, screenshots and startup-test conditions.

Splash uses a 2,000 ms minimum measured with elapsedRealtime after its first pre-draw. It also waits for the exercise catalogue, routes only while resumed, and guards duplicate launches. Recreation starts a fresh minimum for the newly displayed splash. Catalogue parsing runs off the main thread.

Onboarding completion is stored separately from authentication in the `onboarding` preferences. Finishing the final page (including the existing final-page swipe) records completion. Subsequent launches open Home for signed-in users or Login otherwise. Explicit Login/Register intents remain supported. Existing installations without the flag see the introduction once. The Home coach-mark tour remains independent.

Both the empty Home setup action and an attempted workout without a training plan show the existing setup explanation without opening Profile. Selecting Home returns to its root rather than restoring a saved stack containing Profile.

## Artwork

All 30 catalogue exercises have movement-guide resources in `app/src/main/res/drawable-nodpi/exercise_guide_*.png`. Twenty-nine were generated with the built-in image_gen tool; the original dumbbell-lunge resource was preserved. All are transparent RGBA PNGs at least 1,600 px wide. Titles select resources using the existing normalized-name mapping; unknown exercises retain the generic guide.

The source of truth is `EXERCISE_GUIDE_IMAGE_SPEC.json`. Per-exercise prompts and resource slugs are recorded in `exercise-guide-prompts.json`. Reverse fly, preacher curl, leg press and pec deck received targeted corrections after visual review. Generated artwork was copied into the project; no runtime dependency on generator output paths is required.

## Validation

- Debug APK and Android test APK assembled with OpenJDK 23; Android lint passed with existing project warnings.
- `StartupNavigationTest`: programmatic Profile navigation followed by other tabs and Home; completed onboarding routing and recreation; splash remains resumed at 1.5 seconds after recreation and exits after its minimum. All three tests passed on the connected emulator.
- Checked all 30 catalogue names have artwork mappings, all 30 files exist, and every file has RGBA format and minimum width.
- Reviewed the full artwork contact sheet and a rendered dark-theme splash. Build reports contain `exercise-guides-preview.png` and `splash-review.png`.

The initial build attempt used an IntelliJ JBR without jlink; using the installed OpenJDK 23 resolved this environment issue. Small-screen/font-scale and light-theme visual stress checks have not been run on additional device configurations.
