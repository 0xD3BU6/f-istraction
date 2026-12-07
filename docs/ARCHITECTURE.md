# Architecture

Two Gradle modules keep business rules independent of Android:

```
:core  (pure Kotlin/JVM, unit-tested)
  dev.fistraction.core.apps      app model, ExemptionPolicy, AppSelection, AppRuleRepository  [M1]
  dev.fistraction.core.session   countdown + schedule model, SessionManager, time evaluation  [M2]
  dev.fistraction.core.enforce   EnforcementEngine: (foreground pkg, now, rules) -> decision  [M3]
  dev.fistraction.core.attempts  AttemptTracker + escalation policy                           [M4]

:app   (Android)
  dev.fistraction.data           Room database, repository implementations   (Persistence Layer)
  dev.fistraction.platform.apps  installed-app discovery, essential packages, icons
  dev.fistraction.platform.monitor  AccessibilityService               (Application Monitor) [M3]
  dev.fistraction.platform.block    overlay window host                (Blocking UI host)    [M3]
  dev.fistraction.ui             Compose screens and ViewModels
  AppContainer                   manual dependency wiring
```

Mapping to the brief's components:

| Component | Where | Android-free? |
|---|---|---|
| Application Monitor | `platform.monitor` | No: thin adapter that turns accessibility events into `ForegroundChange(pkg, at)` |
| Enforcement Engine | `core.enforce` | Yes |
| Rule Engine | `core.apps` + `core.session` (schedules, exemptions) | Yes |
| Session Manager | `core.session` | Yes; takes a `Clock` |
| Blocking UI | `ui.block` (Compose) hosted by `platform.block` | No |
| Attempt Tracker | `core.attempts` | Yes |
| Persistence Layer | `data` (Room) behind interfaces declared in `core` | No |

## Decisions

- **Room over DataStore.** Rules, sessions, schedules and attempt counts are relational and
  queried together; Room gives transactions, a versioned schema (`app/schemas/`) and Flows.
  DataStore may be added later for a handful of scalar preferences.
- **One `app_rules` table with a `rule` column** makes blocked and exempt mutually exclusive.
- **Essential packages are resolved at read time** (default launcher, dialer, keyboard, SMS app,
  settings) and always override stored rules, so a stale rule can never lock the user out.
- **Only launchable apps are listed**, discovered via a `<queries>` launcher intent. No
  `QUERY_ALL_PACKAGES`.
- **No INTERNET permission**, no backup or device transfer of app data
  (`data_extraction_rules.xml`).
- **No DI framework**; `AppContainer` is enough at this size.
- **Versions** are pinned in `gradle/libs.versions.toml` (AGP 8.13.2, Kotlin 2.0.21,
  Compose BOM 2024.09.00, Room 2.6.1). They were chosen to match the local Gradle cache and can
  be bumped together later.
