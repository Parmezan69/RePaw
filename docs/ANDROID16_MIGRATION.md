# Repaw — Stage 0: Android 16 / API 36

Validation date: 2026-10-25.

## Result and scope

`targetSdk` changes from 35 to 36. `compileSdk` was already 36 and remains 36;
`minSdk` remains 26. No production Kotlin, XML layouts, navigation graphs,
themes, database schemas, or business rules are changed.

No dependency update was required by the build or the tested runtime scenarios.
This is an emulator-validated target SDK migration, not a claim of complete
device coverage or release readiness. The limitations below remain explicit.
The Home redesign has not started.

## Build toolchain and dependency review

| Component | Version / outcome |
| --- | --- |
| Android Gradle Plugin | 8.9.3, retained; resource processing and AAR metadata checks passed |
| Gradle wrapper | 8.11.1, retained |
| Kotlin Gradle plugin | 2.1.0, retained |
| KSP | 2.1.0-1.0.29, retained; Room and Moshi generation passed |
| Safe Args | 2.9.5, retained; generation passed |
| Build JDK | OpenJDK 23.0.1 |
| Java / Kotlin bytecode | 17, unchanged |
| Activity / AppCompat / Core | 1.11.0 / 1.7.1 / 1.17.0 |
| Material / ConstraintLayout | 1.13.0 / 2.2.1 |
| Navigation | 2.9.5 |
| CameraX / barcode scanning | 1.3.4 / play-services-mlkit-barcode-scanning 18.3.1 |
| Firebase Auth | BOM 34.1.0 resolves firebase-auth 24.0.1; existing auth-ktx declaration remains 23.2.1 |
| Google Sign-In | play-services-auth 21.2.0 |
| Room | 2.8.3 |
| Resolved Kotlin stdlib / Coroutines core | 2.1.20 / 1.9.0 through existing transitive constraints |

Retrofit/OkHttp, Glide, Lottie, MPAndroidChart, Koin and the remaining dependencies
were also resolved without changes. The resolved runtime dependency graph is
saved locally under `app/build/api36-audit/resolved-dependencies.txt`.

The current Android API-level table lists AGP 8.9.1 as the minimum for API 36.
Kotlin 2.1.0 is outside its published fully supported Gradle/AGP matrix for this
project's combination. The successful build establishes practical compatibility
for the exercised configuration; it does not extend Kotlin's support guarantee.
No warning suppression or forced upgrade was introduced.

The first baseline build used the IntelliJ 2023.2.1 JBR 17 and failed because that
installation does not contain `bin/jlink.exe`. Using the installed full OpenJDK
23.0.1 fixed the local build environment without changing project configuration.
Gradle's embedded Kotlin version is distinct from the project's Kotlin plugin.

## Build and lint evidence

Commands, from the project root in PowerShell:

```powershell
$env:JAVA_HOME='C:\Users\vlad\.jdks\openjdk-23.0.1'
.\gradlew.bat :app:assembleDebug :app:lintDebug --console=plain
.\gradlew.bat :app:dependencies --configuration debugRuntimeClasspath --console=plain --offline
```

| Configuration | assembleDebug | lintDebug |
| --- | --- | --- |
| Baseline: compile 36, target 35, min 26 | Passed | Passed: 0 errors, 621 warnings |
| Migrated: compile 36, target 36, min 26 | Passed | Passed: 0 errors, 620 warnings |

Comparison of lint issue IDs/counts found only removal of `OldTargetApi`.
No new lint diagnostics were introduced. Existing warnings and deprecations
(including Google Sign-In, Room and system-bar color APIs) were not hidden or
fixed as unrelated cleanup.

Installed package metadata on both tested emulators confirms `minSdk=26` and
`targetSdk=36`. The baseline APK and lint XML/text were preserved before changing
the target SDK.

## Runtime checks

Devices:

- Android 16 / API 36: existing Pixel 9 Pro x86_64 emulator, 1280x2856 at 480dpi.
- Android 15 / API 35: isolated temporary x86_64 emulator using the installed
  Google Play system image, 1080x1920 at 420dpi. Its local profile/meal fixtures
  were created through the UI, not through a successful remote sign-in.
- Both kernels report a 4096-byte memory page size.

| Area | Observed result |
| --- | --- |
| Launch and onboarding | Splash and all three onboarding pages exercised on API 36; fresh launch through onboarding to login exercised on API 35 |
| Existing authenticated session | API 36 onboarding continued into Home with the existing session |
| Login / registration | API 35 forms, empty-input validation, keyboard focus and navigation exercised |
| Google Sign-In | API 35 opened the Google authentication Activity; cancelling returned to registration, displayed cancellation error 12501 and re-enabled actions |
| Main navigation and themes | Home, Progress, Nutrition and Profile exercised; light/dark switching checked on both OS versions |
| Profile and plan | API 36 settings opened without saving user changes; API 35 disposable local profile, training day and Push preset saved successfully |
| Workout preparation | Actual planned future day selected; preparation opened on both OS versions |
| Warm-up | API 36 countdown start/pause and return to preparation passed |
| Workout timer | API 36 start/pause passed; time and draft survived display resizing and rotation. API 35 workout start/pause passed |
| Exercise modals | API 36 set editor and exercise guide opened, including nested guide; system Back returned to the editor; editor closed back to training |
| Finish / pulse | Both OS versions navigated to finish and pulse. API 36 camera denial, repeated request and one-time grant exercised; measuring state and camera connect/disconnect observed |
| CameraX scanner | Preview opened and returned to Nutrition on API 36 and API 35; camera service logs confirm API 36 camera connection and disconnection |
| Nutrition goals / IME | API 36 goals sheet opened; `dumpsys input_method` confirmed visible IME. Settled screenshot shows fields and Cancel/Save above the keyboard; sheet cancelled without saving |
| Manual food logging | API 35 test meal with 100 kcal and zero macros saved, appeared in the list, and was deleted; summary returned to 0 kcal |
| System Back | API 36 completed edge gestures returned guide → editor and settings → profile; ordinary Back navigation returned through workout screens |
| Three-button navigation | API 36 Home exercised after temporarily selecting the three-button system overlay; gestural overlay restored |
| Large display and rotation | API 36 display changed to 1920x1200 at 240dpi (1280x800dp), then rotated; workout and set sheet remained usable, timer pause/draft retained |
| Process restart | API 36 app was force-stopped and relaunched; profile data remained available |
| Crash buffers | No app crash entries observed in the queried crash buffers on either emulator |

Display size/density, rotation settings, gestural navigation and hardware-keyboard
IME preference on the existing API 36 emulator were restored to their recorded
values. Its original light theme was restored. No workout was saved there during
testing. The API 35 test meal was deleted only from the isolated temporary device.

## Visual comparison and local artifacts

Before/after screenshots and UI hierarchies are stored in the ignored directory
`app/build/api36-audit/emulator-5554/`; Android 15 evidence is under
`app/build/api36-audit/emulator-5556/`.

The baseline and migrated dark Profile hierarchies have identical resource IDs,
View classes and bounds. Screenshots were reviewed for representative main,
training, modal, keyboard and large-display states. This is not a pixel-perfect
golden test: status-bar time, animations and dynamic content can differ.

Other local artifacts:

- `app/build/api36-audit/baseline-target35.apk`
- `app/build/api36-audit/baseline-lint.xml` and `baseline-lint.txt`
- `app/build/api36-audit/target36-build.log`
- `app/build/reports/lint-results-debug.html` and XML/text reports
- `app/build/outputs/apk/debug/app-debug.apk` (migrated APK)

These generated files, emulator images and diagnostic helpers are not committed.

## Compatibility assessment and remaining limits

The project already calls `enableEdgeToEdge()` and uses AndroidX Navigation and
`OnBackPressedDispatcher`. No legacy `onBackPressed()` override, KEYCODE_BACK
interception, orientation lock, resize restriction or edge-to-edge opt-out was
found in application sources. No target-36-specific regression requiring a
production UI change was reproduced in the exercised scenarios.

The following checks are partial or remain outside this emulator validation:

- Successful new email/password registration/login and successful Google OAuth
  were not tested: no new external account or credentials were supplied.
- Barcode lookup with a real product/network result and accurate pulse capture
  require additional fixtures or a physical device. Saving a workout dependent
  on real pulse data was not asserted.
- Predictive Back completion was exercised. Attempts to synthesize a cancelled
  gesture with adb completed the navigation instead; cancellation/progress
  animation remains unverified and is not reported as passed.
- Display resizing and recreation were exercised; an actual freeform or
  split-screen session, foldable hinge and physical cutout variations were not.
- The Activity/ViewBinding owners were inspected; no exhaustive process-death,
  font-scale or all-screen/all-theme regression suite was run.
- A static APK check found existing CameraX
  `lib/x86_64/libimage_processing_util_jni.so` PT_LOAD alignment of 4096 bytes.
  `libdatastore_shared_counter.so` is aligned to 16384 bytes. The CameraX limitation
  is also present in the baseline APK and was not caused by changing targetSdk.
  Native 16 KB compatibility is **not confirmed**. A separate targeted CameraX
  alignment update and 16 KB-device validation remain necessary before claiming
  native 16 KB support or Google Play release readiness. No backcompat opt-in or
  warning suppression was added to conceal it.

Existing visual problems, stale Home state labels, raw authentication errors,
scanner failure-state limitations, fixed modal heights and optional-pulse flow
issues remain separate from this target SDK migration.

## References

- [Android 16 target-specific behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16)
- [Android 16 changes affecting all apps](https://developer.android.com/about/versions/16/behavior-changes-all)
- [Minimum AGP versions for API levels](https://developer.android.com/build/releases/about-agp)
- [Kotlin Gradle plugin compatibility](https://kotlinlang.org/docs/gradle-configure-project.html)
- [Native 16 KB page-size compatibility](https://developer.android.com/guide/practices/page-sizes)

Stage 0 ends here. Home and every subsequent redesign iteration require the
next user confirmation.
