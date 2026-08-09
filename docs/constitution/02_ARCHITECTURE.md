# Architecture

```text
Compose UI -> ViewModel -> app coordinator
                         -> app Room configuration
                         -> prayer calculator/projector
                         -> published ModeKit APIs
                         -> Android platform
```

Durable app configuration is committed before recalculation changes runtime intent. ModeKit runtime commits rules/sessions/outbox before platform effects. Receivers are thin bounded adapters into the coordinator.

Repository and dependency rules are normative in [`PROJECT_BOUNDARY.md`](../architecture/PROJECT_BOUNDARY.md).
