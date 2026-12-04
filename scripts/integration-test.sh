#!/usr/bin/env bash
# End-to-end check of the HamedOS Debian image under PRoot on a 64-bit ARM
# Linux machine (GitHub arm64 runner). Uses the same binds and scripts as the
# app; only the Termux-only proot flags are left out.
# Usage: scripts/integration-test.sh <hamedos-rootfs-arm64.tar.gz>
set -euo pipefail
TGZ="$1"
BASE="$(mktemp -d)"
ROOTFS="$BASE/rootfs"; HOME_DIR="$BASE/home"
mkdir -p "$ROOTFS" "$HOME_DIR"
echo "== extracting"
tar -xzf "$TGZ" -C "$ROOTFS" --no-same-owner --exclude='./dev/*'
printf 'nameserver 8.8.8.8\nnameserver 1.1.1.1\n' > "$ROOTFS/etc/resolv.conf.hos"
rm -f "$ROOTFS/etc/resolv.conf"; mv "$ROOTFS/etc/resolv.conf.hos" "$ROOTFS/etc/resolv.conf"
cp -a "$ROOTFS/root/." "$HOME_DIR/" 2>/dev/null || true
# Like the app (OverlaySync): HamedOS's own files from this commit replace the image's copies.
cp -a "$(dirname "$0")/../rootfs/app-assets/overlay/." "$ROOTFS/"

# Use the Termux-only flags when this proot build has them.
FLAGS=()
for f in --kill-on-exit --link2symlink --sysvipc; do
  proot --help 2>&1 | grep -q -- "$f" && FLAGS+=("$f")
done
echo "proot flags: ${FLAGS[*]:-none}"

ROOT_FLAG=(-0)
run() { # run <env...> -- <command>   (ROOT_FLAG=() runs as the real user, like the app's desktop)
  local envs=()
  while [ "$1" != "--" ]; do envs+=("$1"); shift; done; shift
  proot "${FLAGS[@]}" "${ROOT_FLAG[@]}" -r "$ROOTFS" \
    -b /dev -b /proc -b /sys -b "$ROOTFS/tmp:/dev/shm" -b "$HOME_DIR:/root" -w /root \
    /usr/bin/env -i HOME=/root USER=root LANG=C.UTF-8 TERM=xterm-256color TMPDIR=/tmp \
    PATH=/root/.local/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
    "${envs[@]}" /bin/bash -lc "$*"
}

wait_port() { for _ in $(seq 1 "$2"); do curl -s -o /dev/null "http://127.0.0.1:$1/" && return 0; sleep 1; done; return 1; }

echo "== basic commands"
run -- 'uname -m; id; cat /etc/hamedos-release; node --version; git --version; echo "login PATH=$PATH"'
run -- 'bash -ic "echo interactive PATH=\$PATH" 2>/dev/null'

echo "== terminal service"
TOKEN=testtoken123
run HOS_TOKEN=$TOKEN HOS_REAL_UID=$(id -u) HOS_REAL_GID=$(id -g) -- 'exec /usr/local/bin/hamedos-terminal-service' > "$BASE/terminal.log" 2>&1 &
wait_port 7681 60 || { cat "$BASE/terminal.log"; exit 1; }
code=$(curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:7681/)
[ "$code" = "401" ] || { echo "expected 401 without password, got $code"; exit 1; }
curl -fsS -u "hamedos:$TOKEN" http://127.0.0.1:7681/ -o "$BASE/terminal.html"
grep -qi "<html" "$BASE/terminal.html" || { echo "terminal page missing"; exit 1; }
echo "terminal page OK (auth enforced)"

echo "== links open in the phone browser (xdg-open bridge)"
run -- 'xdg-open https://example.com/hamedos-test && ls /tmp/hamedos/open/*.url && cat /tmp/hamedos/open/*.url && rm -f /tmp/hamedos/open/*.url'
run -- 'hamedos-update-app && grep -qx update-app /tmp/hamedos/open/*.action && rm -f /tmp/hamedos/open/*.action && echo "update request OK"'

echo "== desktop"
# Same split as the app: X server as fake root, XFCE as the real user.
run HOS_VNC_PASS=abcd1234 -- 'exec /usr/local/bin/hamedos-xserver' > "$BASE/xserver.log" 2>&1 &
for _ in $(seq 1 100); do [ -S "$ROOTFS/tmp/.X11-unix/X1" ] && break; sleep 0.2; done
[ -S "$ROOTFS/tmp/.X11-unix/X1" ] || { echo "X server did not start"; cat "$BASE/xserver.log"; exit 1; }
ROOT_FLAG=()
run -- 'exec /usr/local/bin/hamedos-desktop' > "$BASE/desktop.log" 2>&1 &
ROOT_FLAG=(-0)
wait_port 6080 120 || { cat "$BASE/desktop.log"; exit 1; }
curl -fsS http://127.0.0.1:6080/vnc.html -o "$BASE/vnc.html"
grep -qi "noVNC" "$BASE/vnc.html" || { echo "noVNC page missing"; exit 1; }
echo "noVNC page OK"
sleep 25
pgrep -fa "xfce4-session|xfwm4|xfce4-panel|xfdesktop|xfconfd|xfsettingsd|dbus" || true
for part in xfwm4 xfce4-panel xfdesktop; do
  pgrep -f "$part" >/dev/null || { echo "XFCE part not running: $part"; echo "--- xfce.log"; cat "$ROOTFS/tmp/hamedos/xfce.log"; echo "--- desktop.log"; cat "$BASE/desktop.log"; exit 1; }
done
echo "XFCE OK (window manager, panel, desktop)"

echo "== HamedOS terminal window (root, like the app opens it)"
run -- 'exec /usr/local/bin/hamedos-terminal-window' > "$BASE/termwin.log" 2>&1 &
sleep 6
pgrep -fa "xfce4-terminal" || {
  echo "HamedOS terminal window not open"; cat "$BASE/termwin.log"
  run -- 'export DISPLAY=:1; timeout 8 xfce4-terminal --disable-server --hold --command "bash -c \"echo hello; tmux -S /tmp/hamedos/tmux.sock ls; sleep 20\""; echo "plain rc=$?"'
  run -- 'export DISPLAY=:1 DBUS_SESSION_BUS_ADDRESS=disabled: NO_AT_BRIDGE=1; timeout 8 xfce4-terminal --disable-server --maximize --title HamedOS --font "Noto Sans Mono 13" --color-bg "#0B1014" --color-text "#F2F6F7" --hide-menubar --command /usr/local/bin/hamedos-shell; echo "full rc=$?"'
  exit 1; }
run -- 'tmux -S /tmp/hamedos/tmux.sock list-clients' || true
echo "desktop terminal OK"

if [ -n "${HOS_SCREENS_DIR:-}" ]; then
  echo "== browser view (phone-sized)"
  python3 "$(dirname "$0")/screens.py" "$TOKEN" abcd1234 "$HOS_SCREENS_DIR" || { echo "browser view check failed"; FAILED_VIEW=1; }
  run -- 'tail -n 30 /tmp/hamedos/xfce.log; tail -n 15 /tmp/hamedos/xvnc.log' || true
fi

echo "== Claude Code install (informational)"
if run -- 'hamedos-install-claude'; then
  # A fresh login shell, like opening the terminal again on the phone.
  run -- 'echo "PATH=$PATH"; ls -la ~/.local/bin; claude --version' \
    || echo "::warning::Claude Code installed but did not start in CI"
else
  echo "::warning::Claude Code install did not finish in CI"
fi

[ -z "${FAILED_VIEW:-}" ] || exit 1
echo "ALL CHECKS PASSED"
