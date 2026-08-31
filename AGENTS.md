# AGENTS.md — HRIS Android

This repository is the native Android companion for the HRIS SaaS. It is deliberately
separate from the Flask backend and must remain a client of the versioned Mobile API.

## Current boundary

- A2 builds only the CLI-first application shell.
- The final immutable application ID is `id.my.feira.app.hris.mobile`.
- `minSdk = 26`, `targetSdk = 36`, phone portrait, and Bahasa Indonesia are the V1 baseline.
- Do not add authentication, API calls, Room, WorkManager, camera, location, FCM, or
  Attendance behavior until their gated phases are explicitly authorized.
- Do not duplicate server business rules or make Kotlin a source of Attendance,
  roster, approval, or Payroll truth.

## Safety

- Never commit credentials, signing material, a production URL, customer data, tokens,
  screenshots with employee data, or `local.properties`.
- Release signing and Play Console actions require explicit owner authorization.
- Preserve tenant isolation and server-returned capabilities when A3+ work begins.

## Required local verification

Run from a clean shell with JDK 17 and Android SDK Platform 36 / Build Tools 36.0.0:

```text
./gradlew --version
./gradlew clean assembleDebug lintDebug
```

On Windows PowerShell use `./gradlew.bat` instead. See `README.md` for the full
CLI-first setup and artifact checksum commands.

