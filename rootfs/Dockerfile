# HamedOS Debian root filesystem (arm64).
# Built natively on a GitHub arm64 runner, exported, then repacked by pack.py
# into a plain .tar.gz that the HamedOS app extracts on the phone.
FROM --platform=linux/arm64 debian:trixie

ENV DEBIAN_FRONTEND=noninteractive

RUN apt-get update && apt-get install -y --no-install-recommends \
      ca-certificates curl wget git nano less procps psmisc locales tzdata \
      bash-completion tmux unzip xz-utils openssh-client python3 \
      dbus dbus-x11 xauth x11-xkb-utils x11-xserver-utils \
      xfce4 xfce4-terminal thunar mousepad adwaita-icon-theme \
      tigervnc-standalone-server tigervnc-tools novnc websockify ttyd \
      fonts-noto-core fonts-dejavu-core \
      nodejs npm \
 && sed -i -e 's/^# *en_US.UTF-8/en_US.UTF-8/' -e 's/^# *ar_KW.UTF-8/ar_KW.UTF-8/' /etc/locale.gen \
 && locale-gen \
 && ln -sf /usr/share/zoneinfo/Asia/Kuwait /etc/localtime && echo "Asia/Kuwait" > /etc/timezone \
 && (sed -i 's/name="use_compositing" type="bool" value="true"/name="use_compositing" type="bool" value="false"/' \
       /etc/xdg/xfce4/xfconf/xfce-perchannel-xml/xfwm4.xml || true) \
 && apt-get clean \
 && rm -rf /var/lib/apt/lists/* /var/cache/apt/*.bin /usr/share/man/*

COPY overlay/ /
RUN chmod 755 /usr/local/bin/hamedos-* \
 && echo "hamedos" > /etc/hostname
