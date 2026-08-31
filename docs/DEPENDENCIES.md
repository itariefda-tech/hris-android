# Dependency Inventory — A2

This foundation intentionally has a small, pinned dependency set. Versions are owned
by `gradle/libs.versions.toml`; dynamic versions are forbidden. The AndroidX versions
are intentionally API-36-compatible; do not raise `compileSdk` or `targetSdk` merely to
adopt a newer library without a reviewed platform decision.

| Dependency group | Purpose | License family / review note |
|---|---|---|
| Android Gradle Plugin / Gradle | Android build | Apache-2.0; pinned toolchain |
| AndroidX Core, Activity, Lifecycle, Compose | Android and Compose shell | Apache-2.0; official AndroidX artifacts |
| Material 3 | Baseline accessible UI | Apache-2.0; official AndroidX artifact |
| JUnit / AndroidX Test / Espresso | Test foundation | EPL-1.0 / Apache-2.0; test-only |

No networking, persistence, camera, location, analytics, crash reporting, token, or
third-party DI dependency is present in A2. Additions require a concrete owner,
license/security review, and a phase-authorized use case.
