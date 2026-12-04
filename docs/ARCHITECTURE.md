# HamedOS Architecture

## Product definition
HamedOS Launcher is an Android app that manages an independent Linux user-space environment alongside Android. Android remains the host OS and kernel.

## Modules
1. `ui`: Compose screens and user interaction.
2. `domain`: use cases and state models.
3. `runtime-api`: interface for install/start/stop/status/logs.
4. `runtime-proot` (future): selected Linux execution backend.
5. `storage`: rootfs metadata, user data, backup/restore.
6. `desktop` (future): graphical session integration.

## Initial runtime contract
The UI must not execute shell commands directly. It calls a `LinuxRuntime` interface. The first build may use `MockLinuxRuntime` so UI work can proceed independently.

Expected operations:
- `install()`
- `start()`
- `stop()`
- `getStatus()`
- `getLogs()`

The actual runtime implementation must be selected and tested separately. Do not assume a PRoot process survives Android background restrictions.

## Data separation
- App configuration: app-private storage.
- Root filesystem: versioned and replaceable.
- Linux home: persistent and not deleted by routine upgrades.
- Backups: user-selected location via Storage Access Framework.

## Security
- No root in initial scope.
- No arbitrary command execution from UI input.
- Validate downloaded artifacts with SHA-256.
- Reject archive path traversal.
- Explain storage permissions.
- Preserve user data on failed upgrades.

## Device constraints
The Samsung S25 Ultra uses an Android host environment. ARM64 compatibility alone does not guarantee GPU acceleration, modem, camera, fingerprint, or full hardware access.
