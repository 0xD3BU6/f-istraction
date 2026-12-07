# Known limitations and bypass conditions

f-istraction raises the cost of opening a distracting app. It is not unbreakable, and the app
says so in its UI. These are the known ways enforcement can stop or be bypassed.

## Tested on a real device (vivo 1938, Android 12 / Funtouch OS)

| Attempt | Result |
|---|---|
| Tap the launcher icon | Blocked; block screen within one window event, app sent to background |
| Deep link (`VIEW https://www.instagram.com/...`) | Blocked (the link opens an Instagram activity, which fires a window event) |
| 5 launches in under 2 s | Blocked every time |
| Switch from the recent-apps screen | Blocked (window event fires on task switch) |
| Escalation | Attempts 1 / 2–3 / 4+ show reminder / prominent / distraction-free screens |
| **OEM battery manager** | **Bypass.** `com.vivo.abe` force-stopped f-istraction ~13 min into a session (`ApplicationExitInfo`: "stop dev.fistraction due to stop by com.vivo.abe"). Android removes a force-stopped app's accessibility service from the enabled list, so blocking stopped silently until re-enabled. |

### Mitigations for the force-stop bypass

1. While a session is active the service now runs as a foreground service with an ongoing
   "Focusing until …" notification. This raises process priority and makes the session visible.
2. The dashboard shows a red warning if a session is active but the service is off.
3. Settings → *Keep f-istraction running* links to App info so the user can allow background
   activity / high background power use, and suggests locking the app in recents.
4. Optional self-heal: after `adb shell pm grant dev.fistraction android.permission.WRITE_SECURE_SETTINGS`,
   f-istraction re-enables its own service when its process next starts *during an active
   session*. A force-stopped app cannot run any code, so this cannot react instantly; it
   restores enforcement the next time the user opens f-istraction.

None of these can stop an OEM from force-stopping the app. Only the user's battery settings can.

## The user can turn enforcement off

- **Disabling the accessibility service** in system Settings stops enforcement immediately.
  Settings stays reachable on purpose. The dashboard shows "Enforcement off".
- **Force-stopping, clearing data or uninstalling f-istraction** ends enforcement. Clearing data
  also deletes the session.
- **Changing the system clock.** Sessions use wall-clock timestamps so they survive reboot.
  Moving the clock forward ends them early. Planned mitigation: record `elapsedRealtime` at
  session start and listen for `ACTION_TIME_CHANGED`.
- **Safe mode** disables all third-party accessibility services.

## Android and OEM behaviour

- **Before first unlock after reboot**, accessibility services are not running. Apps cannot be
  opened in that state anyway; the service is rebound after unlock.
- **Restricted settings (Android 13+)**: sideloaded builds must have "Allow restricted
  settings" enabled before the service can be turned on.
- **Detection gaps not yet tested**: picture-in-picture windows, bubbles, an unfocused
  split-screen pane, app clones (Vivo "App clone" runs a second copy under user 999).
- **Brief flash**: the blocked app's first frame may be visible before the overlay is drawn.

## By design

- The always-allowed list (launcher, phone/emergency, settings, keyboard, default SMS app,
  System UI, f-istraction) cannot be blocked, even if a stale rule says otherwise.
- The block screen disappears as soon as an allowed, non-launcher app comes to the front
  (e.g. answering a call), and the distraction-free wait is capped at 30 s.
- Web versions of blocked services in a browser are not blocked. f-istraction does not read
  browsing history or screen content.
