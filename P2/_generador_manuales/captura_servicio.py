import os, sys
from playwright.sync_api import sync_playwright
AQUI = os.path.dirname(os.path.abspath(__file__))
tg, url = sys.argv[1], sys.argv[2]
d = os.path.join(AQUI, "capturas", tg); os.makedirs(d, exist_ok=True)
with sync_playwright() as p:
    b = p.chromium.launch(channel="chrome", headless=True)
    pg = b.new_page(viewport={"width": 1280, "height": 760})
    pg.goto(url, wait_until="networkidle"); pg.wait_for_timeout(1500)
    pg.screenshot(path=os.path.join(d, "03_servicio_prueba.png")); b.close()
print("ok", tg)
