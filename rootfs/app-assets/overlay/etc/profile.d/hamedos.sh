# HamedOS shell defaults.
export PATH="$HOME/.local/bin:$PATH"
export LANG="${LANG:-C.UTF-8}"
export EDITOR="${EDITOR:-nano}"
# Links (e.g. Claude Code sign-in) open in the phone's browser.
export BROWSER=/usr/local/bin/hamedos-open
if [ -n "${PS1:-}" ] && [ -z "${HOS_MOTD_SHOWN:-}" ] && [ -r /etc/hamedos-motd ]; then
  export HOS_MOTD_SHOWN=1
  cat /etc/hamedos-motd
fi
