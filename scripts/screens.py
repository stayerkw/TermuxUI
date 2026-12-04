#!/usr/bin/env python3
"""Open the HamedOS terminal and desktop pages like the phone's WebView does
(phone-sized viewport, touch) and save screenshots + what the page shows.
Usage: screens.py <terminal-token> <vnc-password> <out-dir>"""
import sys
from playwright.sync_api import sync_playwright

token, vnc, out = sys.argv[1:4]
ok = True
with sync_playwright() as p:
    browser = p.chromium.launch()
    ctx = browser.new_context(
        viewport={"width": 412, "height": 860}, device_scale_factor=2.6,
        is_mobile=True, has_touch=True,
        http_credentials={"username": "hamedos", "password": token},
    )
    page = ctx.new_page()
    page.on("console", lambda m: print(f"[terminal console] {m.type}: {m.text}"))
    page.goto("http://127.0.0.1:7681/?rendererType=dom")
    page.wait_for_timeout(6000)
    page.screenshot(path=f"{out}/terminal.png")
    text = page.evaluate("() => { const r = document.querySelector('.xterm-rows'); return r ? r.innerText : 'NO .xterm-rows' }")
    print("TERMINAL TEXT >>>", text.strip()[:600])
    if "root@" not in text and "#" not in text:
        ok = False
        print("terminal shows no prompt")

    page2 = ctx.new_page()
    page2.on("console", lambda m: print(f"[desktop console] {m.type}: {m.text}"))
    page2.goto(f"http://127.0.0.1:6080/vnc.html?autoconnect=true&reconnect=true&resize=remote&show_dot=true&password={vnc}")
    page2.wait_for_timeout(12000)
    page2.screenshot(path=f"{out}/desktop.png")
    status = page2.evaluate("() => { const s = document.getElementById('noVNC_status'); return s ? s.innerText : '' }")
    print("NOVNC STATUS >>>", status)
    # How much of the remote screen is not black (a working XFCE fills it).
    lit = page2.evaluate("""() => {
      const c = document.querySelector('#noVNC_container canvas, canvas');
      if (!c || !c.width) return -1;
      const d = c.getContext('2d').getImageData(0, 0, c.width, c.height).data;
      let n = 0; for (let i = 0; i < d.length; i += 16) if (d[i] + d[i+1] + d[i+2] > 60) n++;
      return n / (d.length / 16);
    }""")
    print("DESKTOP NON-BLACK FRACTION >>>", lit)
    if lit < 0.03:
        ok = False
    browser.close()
sys.exit(0 if ok else 1)
