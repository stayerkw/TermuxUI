# Third-party software in HamedOS

HamedOS Launcher's own code is in this repository. The APK and the Debian image
also contain third-party open-source software, used unchanged:

| Component | Where | License | Source |
|---|---|---|---|
| PRoot (Termux build) | APK: `lib/arm64-v8a/libproot.so`, `libproot-loader.so` | GPL-2.0 | https://github.com/termux/proot |
| talloc | APK: `lib/arm64-v8a/libtalloc.so` | LGPL-3.0 | https://talloc.samba.org |
| libandroid-shmem | APK: `lib/arm64-v8a/libandroid-shmem.so` | BSD-3-Clause | https://github.com/termux/libandroid-shmem |
| AndroidX / Jetpack Compose | APK | Apache-2.0 | https://developer.android.com/jetpack |
| Debian 13 "trixie" and its packages (XFCE, TigerVNC, noVNC, websockify, ttyd, tmux, Node.js, Noto fonts, …) | Debian image (`rootfs-v*` release) | Each package's own license, listed in `/usr/share/doc/*/copyright` inside Debian | https://www.debian.org |

PRoot and talloc are separate programs that HamedOS starts; the exact Termux
package versions and SHA-256 sums used in each build are recorded in the APK at
`assets/proot-versions.txt`. The source code for these versions is available
from the links above (and from https://github.com/termux/termux-packages).

Claude Code is **not** included. It is downloaded by the user from Anthropic
inside Debian with `hamedos-install-claude`, under Anthropic's own terms.
