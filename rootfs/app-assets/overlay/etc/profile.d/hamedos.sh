# HamedOS shell defaults.
export PATH="$HOME/.local/bin:$PATH"
export LANG="${LANG:-C.UTF-8}"
export EDITOR="${EDITOR:-nano}"
if [ -n "${PS1:-}" ] && [ -z "${HOS_MOTD_SHOWN:-}" ] && [ -r /etc/hamedos-motd ]; then
  export HOS_MOTD_SHOWN=1
  cat /etc/hamedos-motd
fi
