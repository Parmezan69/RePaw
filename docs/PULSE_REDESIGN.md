# Optional pulse check

The workout review now offers **Save workout** as its primary action and
**Measure pulse** as a separate, optional route. On the pulse screen, saving
is available before a reading, after camera permission denial, after a failed
reading, and during measurement. Missing pulse values are saved as null.

Both routes use the same completion flow. It waits for database persistence
before resetting the timer and opening Stats, prevents duplicate saves, and
keeps the workout draft and timer on a save failure. New sessions clear old
pulse readings. Going back to the review retains readings from this session.

The new artwork is a native Canvas heart with a coral gradient, orbit rings,
gentle idle movement and a double beat during measurement. It is decorative
and does not represent measured BPM. Animations respect the system setting
and stop when the screen leaves the foreground. No bitmap or network asset
is required. Light and dark themes have separate heart colors.

Measurement and save actions stay in a fixed footer with navigation-bar
insets. Content scrolls independently; reading cards stack at large font
scales. The actual signal remains separate from the decorative heart.

Camera setup waits for a configured preview, and cancellation invalidates
late camera callbacks. Camera sessions, surfaces, analysis timers and handler
messages are released on cancellation, saving and backgrounding. Sampling is
sequential and bounded to a small bitmap rather than creating sampling and
drawing threads on every tick. The existing local-minimum approach remains;
these changes do not validate the accuracy of camera pulse measurement.

## Validation

- Debug and instrumentation APK assembly passed; all 12 local tests passed.
  Android Lint reported no errors (770 warnings across the project).
- `OptionalPulseFlowTest` covers direct save without pulse, the optional
  route, permission denial, accepted readings across recreation, duplicate
  taps, and saving while the camera is opening.
- All six flow tests passed on Android 16. The theme/action visibility test
  also passed at 360 × 640 dp with 1.8× system font scaling.
- Theme previews use explicitly synthetic readings and label them DEMO.
- Device checks use a headless, read-only Android 16 emulator. Real fingertip
  measurements and accuracy require a physical device.

Preview images are written to `app/build/reports/pulse-redesign-*.png`.
