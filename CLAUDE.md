# HamedOS — instructions for Claude Code

You are working on **HamedOS**: an Android app (Kotlin + Jetpack Compose) that runs
Debian 13 (arm64) under PRoot on the owner's Samsung Galaxy S25 Ultra, with an XFCE
desktop (noVNC) and a web terminal (ttyd + tmux). You may be running *inside* that
Debian, on the phone itself.

## Owner
- Hamed Al-Dahash. Always reply to him in **Arabic**.
- Credit line in the UI: «من تطوير: حامد الدهاش».
- He wants permanent root-cause fixes, not temporary patches.
- He works from his phone: never ask him to edit files by hand or run long manual steps.

## How changes ship
- Branch: `hamedos-foundation` (default). Push → GitHub Actions builds everything:
  - `build-apk.yml` → APK, published as the `hamedos-latest` pre-release.
  - `build-rootfs.yml` (on `rootfs/**` changes) → Debian image, release `rootfs-v<N>`.
  - `integration-test.yml` → boots the image under proot on an arm64 runner and
    checks terminal, desktop and Claude Code. Keep it passing.
- **Changing the Debian image (`rootfs/Dockerfile`, `pack.py`) for existing installs: bump
  `rootfs/VERSION`.** APKs pin the SHA-256 of `rootfs-v<N>`; rebuilding the same
  version breaks installs from older APKs.
- Never commit a release signing key. `app/hamedos-debug.keystore` is debug-only.

## Working from inside HamedOS (on the phone)
- `hamedos-dev` prepares this repo at `/root/HamedOS` (GitHub CLI + sign-in) — then `cd /root/HamedOS && claude`.
- You run as (fake) root in Debian: you may `apt install`, edit configs and the
  scripts in `/usr/local/bin` directly; those changes take effect immediately.
  Files you change there are **kept** across app updates (see `OverlaySync.kt`).
  To make a Linux-side fix permanent for every install, also change it in
  `rootfs/app-assets/overlay/` in this repo and push.
- App (Kotlin) changes cannot be built on the phone: commit, push to
  `hamedos-foundation`, then run `hamedos-update-app --wait` — it waits for the
  GitHub build and asks the app to install it (Hamed confirms on screen).
  The update restarts Linux; resume with `claude --continue`.
- `xdg-open URL` / `$BROWSER` open links in the phone's browser.
- The web terminal (xterm.js) cannot join Arabic letters or show them right-to-left,
  so Arabic looks reversed there. Hamed reads your replies with the app's
  «قراءة» button (Android renders them correctly). Keep replies in Arabic, short
  paragraphs, and put commands/paths on their own lines.
- Before telling Hamed something works, check the GitHub Actions runs
  (`gh run list -R stayerkw/TermuxUI`) — build, tests and the proot integration test.

## Code rules
- Screens never run commands. Everything goes through `runtime/LinuxRuntime.kt`.
- No free-text from the UI to a shell outside the real terminal (ttyd).
- Keep dependencies minimal (Compose, activity, core). Ask before adding libraries.
- Strings live in `values/strings.xml` (English) and `values-ar/strings.xml` (Arabic, default UI).
- Local pages (7681 terminal, 6080 desktop) bind to 127.0.0.1 and need per-session
  passwords — keep it that way; other phone apps can reach localhost.
- Linux-side files: `rootfs/app-assets/overlay/` (scripts in `usr/local/bin/hamedos-*`).
  They ship inside the APK and are copied into Debian on every start, so changing
  them needs only a new APK — no new Debian image and no `rootfs/VERSION` bump.

## Known Android constraints (S25 Ultra, One UI)
- `targetSdk` stays 28 (like Termux) so Linux programs can run; the app is not for Google Play.
- No hard links (use `-nolock` for X, copies in the rootfs), no setuid, some `/proc`
  files hidden (see `FakeProc.kt`).
- Phantom process killer: the user must enable "Disable child process restrictions".
