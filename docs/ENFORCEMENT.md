# Enforcement mechanism: research and decision

Status: decided, to be implemented in Milestone 3. Target: compileSdk/targetSdk 36, minSdk 26.

## The problem

An ordinary Android app cannot intercept another app's launch. There is no API that lets a
third-party app veto `startActivity` for another package. What an app *can* do, with user
consent, is (a) learn which app came to the foreground, and (b) put its own UI on top of it
quickly enough that the blocked app's content is not usable. Every legitimate blocker on
Android works this way. f-istraction will too.

## Options compared

| | AccessibilityService | UsageStatsManager polling | Device admin / owner |
|---|---|---|---|
| Detection | Push: `TYPE_WINDOW_STATE_CHANGED` delivered as the window appears | Pull: `queryEvents()` must be polled | n/a |
| Latency | Typically under ~100 ms | Equal to poll interval (0.5–1 s typical), plus event-flush delay | n/a |
| Keeping it running | Bound by the system while enabled; rebinds after reboot automatically | Needs an always-on foreground service and a persistent notification | n/a |
| Showing our UI | `TYPE_ACCESSIBILITY_OVERLAY` window, no extra permission | Needs `SYSTEM_ALERT_WINDOW` ("display over other apps") to draw or start activities from background | n/a |
| Permissions | User enables the service in Accessibility settings | "Usage access" special permission + overlay permission | Device owner requires factory reset / provisioning |
| Android 13+ sideloading | "Restricted settings" gate: user must first allow it in App info | Not gated the same way | n/a |
| Play policy | Allowed for non-accessibility tools with prominent in-app disclosure + Play Console declaration; must **not** set `isAccessibilityTool` | Usage access is fine; FGS type `specialUse` needs justification | Not available to normal apps |
| Battery | Event-driven, cheap if events are filtered | Constant wake-ups while polling | n/a |

Device owner (`DevicePolicyManager.setPackagesSuspended` / lock task) is the only truly
system-enforced option, but it requires provisioning the device as managed, which is not a
reasonable requirement for a personal tool. Rejected.

`UsageStatsManager` alone cannot provide immediate blocking: it reports history, not a
real-time callback, so blocking would always lag by the poll interval and requires a
permanently running foreground service. Rejected as the primary mechanism. It may be used later
as a *diagnostic* (e.g. "Instagram was used for 4 minutes while the session was active"),
which would reveal enforcement gaps honestly.

## Decision

**Primary mechanism: an `AccessibilityService` that listens only for
`TYPE_WINDOW_STATE_CHANGED`, and blocks via a `TYPE_ACCESSIBILITY_OVERLAY` window plus
`GLOBAL_ACTION_HOME`.**

Flow when Instagram comes to the foreground during an active session:

1. The service receives `TYPE_WINDOW_STATE_CHANGED` with `packageName = com.instagram.android`.
2. The Enforcement Engine checks an in-memory snapshot of active rules (kept fresh from Room via
   a Flow). No disk I/O on the hot path.
3. If blocked: the service adds a full-screen overlay window immediately (covers the content),
   then performs `GLOBAL_ACTION_HOME` so the blocked app moves to the background and stops
   playing media.
4. The overlay shows the blocking screen for the current escalation level. "Go to home screen"
   removes it.
5. The overlay is also removed as soon as a non-blocked, non-launcher app comes to the
   foreground (for example the user taps a notification, or an incoming call screen appears),
   so it can never sit on top of the phone app.

Why an overlay rather than launching our own Activity: starting an Activity from the
background is restricted since Android 10, and the current documentation no longer lists
accessibility services explicitly among the exemptions
([background activity starts](https://developer.android.com/guide/components/activities/background-starts)).
An accessibility overlay window needs no extra permission and is not subject to those
restrictions. An Activity-based screen can be revisited if testing shows it is more robust.

Service configuration (Milestone 3):

- `accessibilityEventTypes="typeWindowStateChanged"` only. No content reading.
- `canRetrieveWindowContent="false"`. We never read text on screen.
- `isAccessibilityTool` not set (it is reserved for disability tools).
- No `packageNames` filter, because blocked packages change at runtime; filtering is done in code.

## Time evaluation

Enforcement is a pure function of `(now, persisted rules)`: a countdown session is
`startedAt..endsAt` in epoch millis, and a schedule is evaluated against local time with
`java.time`. Expiry therefore needs no alarm: the next foreground event after `endsAt` is
simply allowed. Alarms or WorkManager are only used to update notifications and the UI, and
inexact alarms are sufficient, so `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` are not needed.

## Distribution policy

If published on Google Play, the app must:

- show a separate, prominent in-app disclosure before sending the user to Accessibility
  settings, stating that the service only observes which app is in the foreground, that this
  is processed on-device and never transmitted, and require an affirmative tap;
- complete the Accessibility API declaration in Play Console;
- not claim to be an accessibility tool.

Source: [Play Console Help: Use of the AccessibilityService API](https://support.google.com/googleplay/android-developer/answer/10964491).

For sideloaded builds on Android 13+, Android blocks enabling the accessibility service until
the user opens *Settings → Apps → f-istraction → ⋮ → Allow restricted settings*
([Android Help](https://support.google.com/android/answer/12623953)). Onboarding must explain this.
