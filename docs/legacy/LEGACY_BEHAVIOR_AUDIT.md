# Legacy Behavior Audit

**Reference:** tag `legacy-2020-final` (`58f78a9`)  
**Policy:** behavior reference only; no source migration

## Product intent worth preserving

- choose a location;
- obtain daily prayer times;
- select prayer events;
- silence the phone for a bounded period;
- expose method/madhab preferences and upcoming events.

## Implementation that must not return

- Java/RxJava application architecture;
- Retrofit/network prayer-time authority;
- foreground service used to keep scheduling alive;
- direct ringer-mode or global interruption changes;
- one alarm implementation per event without durable session/outbox state;
- hidden rescheduling assumptions after reboot;
- obsolete Room, Hilt, Navigation, and Gradle versions;
- application ID `nz.co.redice.demoservice`;
- broad compatibility libraries and duplicated dependencies.

## Rebuild translation

| Legacy concept | New owner |
|---|---|
| Prayer API response | app-owned offline Adhan calculator |
| `RegularSchedule` / event rows | five stable app-owned prayer rules |
| Alarm service | published ModeKit exact-alarm adapter |
| Audio/ringer service | published ModeKit owned-DND adapter |
| Foreground facade | durable ModeKit runtime and bounded receivers |
| Shared preferences | typed Room configuration with migrations |
| Location helper | explicit one-shot foreground location port |
| Fragment UI | Compose setup/today surfaces |

## Identity note

The old source used `nz.co.redice.demoservice`. The rebuild uses `nz.co.redice.azansilenttime`. No upgrade-path claim is made until previous distribution and signer ownership are established.
