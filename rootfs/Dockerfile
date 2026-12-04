# HamedOS Debian root filesystem (arm64).
# Built natively on a GitHub arm64 runner, exported, then repacked by pack.py
# into a plain .tar.gz that the HamedOS app extracts on the phone.
FROM --platform=linux/arm64 debian:trixie

ENV DEBIAN_FRONTEND=noninteractive

RUN apt-get update && apt-get install -y --no-install-recommends \
      ca-certificates curl wget git nano less procps psmisc locales tzdata \
      bash-completion tmux dtach unzip xz-utils openssh-client python3 \
      dbus dbus-x11 xauth x11-xkb-utils x11-xserver-utils \
      xfce4 xfce4-terminal xfce4-helpers thunar mousepad adwaita-icon-theme \
      tigervnc-standalone-server tigervnc-tools novnc websockify \
      fonts-noto-core fonts-dejavu-core \
      nodejs npm \
 && sed -i -e 's/^# *en_US.UTF-8/en_US.UTF-8/' -e 's/^# *ar_KW.UTF-8/ar_KW.UTF-8/' /etc/locale.gen \
 && locale-gen \
 && ln -sf /usr/share/zoneinfo/Asia/Kuwait /etc/localtime && echo "Asia/Kuwait" > /etc/timezone \
 && (sed -i 's/name="use_compositing" type="bool" value="true"/name="use_compositing" type="bool" value="false"/' \
       /etc/xdg/xfce4/xfconf/xfce-perchannel-xml/xfwm4.xml || true) \
 && apt-get clean \
 && rm -rf /var/lib/apt/lists/* /var/cache/apt/*.bin /usr/share/man/*

# ttyd (web terminal) is not packaged in Debian 13: use the official static
# arm64 build, checked against the release's SHA256SUMS.
ARG TTYD_VERSION=1.7.7
RUN cd /tmp \
 && curl -fsSLO "https://github.com/tsl0922/ttyd/releases/download/${TTYD_VERSION}/ttyd.aarch64" \
 && curl -fsSLO "https://github.com/tsl0922/ttyd/releases/download/${TTYD_VERSION}/SHA256SUMS" \
 && grep -E "[ *]ttyd\.aarch64\$" SHA256SUMS | sha256sum -c - \
 && install -m 755 ttyd.aarch64 /usr/local/bin/ttyd \
 && rm -f ttyd.aarch64 SHA256SUMS \
 && /usr/local/bin/ttyd --version

COPY app-assets/overlay/ /
# ~/.local/bin (where Claude Code installs) must be on PATH in every shell:
# login shells (/etc/profile resets PATH for root) and the XFCE terminal.
RUN chmod 755 /usr/local/bin/hamedos-* \
 && chmod 644 /etc/profile.d/hamedos.sh \
 && sed -i 's|PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"|PATH="/root/.local/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"|' /etc/profile \
 && printf '\n# HamedOS: programs installed per user (Claude Code)\ncase ":$PATH:" in *":$HOME/.local/bin:"*) ;; *) export PATH="$HOME/.local/bin:$PATH" ;; esac\n' >> /etc/bash.bashrc \
 && grep -q "/root/.local/bin" /etc/profile \
 && echo "hamedos" > /etc/hostname
