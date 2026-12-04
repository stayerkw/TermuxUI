# HamedOS Roadmap

## Guiding principle
Build a minimal, testable launcher first. Keep UI, runtime, and Linux filesystem concerns separate. Do not attempt a native Android replacement.

## Phase 0 — Preserve and prepare
- Keep the existing TermuxUI repository as the project home.
- Preserve all existing repository contents before changing them.
- Create a `hamedos-foundation` branch.
- Record the upstream licenses for any reused components.
- Keep PocketLinux backups separate; do not overwrite them.

**Deliverable:** repository foundation and documented scope.

## Phase 1 — Android shell and visual identity
- Kotlin + Jetpack Compose app.
- HamedOS design tokens and icon set.
- Arabic RTL and English resource structure.
- Dashboard with environment status.
- Buttons are initially UI-only or use a mock runtime.
- Basic accessibility and large touch targets.

**Deliverable:** installable UI prototype, clearly marked as simulation until runtime exists.

## Phase 2 — Runtime proof of concept
- Choose and validate a non-root execution approach.
- Install a minimal ARM64 Debian rootfs.
- Verify start/stop, process cleanup, persistence, and logs.
- Keep rootfs and user home separate.
- Verify archive checksums and safe extraction.

**Deliverable:** minimal Debian terminal session on the target phone.

## Phase 3 — Environment manager
- Install, start, stop, status, repair.
- Progress reporting and actionable errors.
- Backup and restore using Android Storage Access Framework.
- Never erase home data during app updates.

**Deliverable:** reliable Linux environment lifecycle.

## Phase 4 — Graphical desktop
- Evaluate Termux:X11 compatibility and launch flow.
- Add optional XFCE session.
- Tune touch targets, scaling, rotation, and keyboard input.
- Validate external display / DeX separately.

**Deliverable:** optional graphical Linux desktop.

## Phase 5 — Android integration
- Notifications, file picker, audio, and lifecycle integration using supported Android APIs.
- Add capabilities only after device tests.
- Do not claim camera, modem, fingerprint, GPU, or privileged hardware support without a tested implementation.

**Deliverable:** documented, tested Android integration.

## Phase 6 — Release engineering
- Automated build and tests.
- Signed APK.
- Versioned rootfs manifest and SHA-256 checksums.
- Backup/restore and recovery documentation.
- Release notes and license notices.

**Deliverable:** HamedOS Launcher 1.0.

## Release gates
A release cannot be called usable until install, first start, clean stop, persistence after force-stop/reboot, backup/restore, and recovery have been tested on the target device.
