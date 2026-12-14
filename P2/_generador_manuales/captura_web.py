"""Captura las pantallas del cliente web (login, cuentas y las tres secciones del mashup) con Chrome controlado por Playwright.
Uso: python captura_web.py TG1.4 http://localhost:5090 [Servidor]
Las credenciales de demostracion de la aplicacion (lmoran) vienen de la variable EUREKA_DEMO_CLAVE o del README del proyecto."""
import os
import sys
import time

from playwright.sync_api import sync_playwright

AQUI = os.path.dirname(os.path.abspath(__file__))
tg, base = sys.argv[1], sys.argv[2]
servidor = sys.argv[3] if len(sys.argv) > 3 else None
usuario = "lmoran"
clave = os.environ.get("EUREKA_DEMO_CLAVE", "Eureka2026!")      # clave de demostracion de la app (esta en el README de cada proyecto)
destino = os.path.join(AQUI, "capturas", tg)
os.makedirs(destino, exist_ok=True)


def shot(pg, nombre, completo=False):
    pg.wait_for_timeout(600)
    pg.screenshot(path=os.path.join(destino, nombre + ".png"), full_page=completo)
    print("  captura", nombre)


with sync_playwright() as p:
    b = p.chromium.launch(channel="chrome", headless=True)
    ctx = b.new_context(viewport={"width": 1280, "height": 820}, locale="es-EC", timezone_id="America/Guayaquil",
                        geolocation={"latitude": -0.2000, "longitude": -78.4900}, permissions=["geolocation"])
    pg = ctx.new_page()
    pg.goto(base, wait_until="networkidle")
    pg.wait_for_selector("input")
    shot(pg, "20_web_login")
    if servidor:
        try:
            pg.locator("summary").first.click()
            pg.locator("input").nth(2).fill(servidor)
        except Exception:
            pass
    ins = pg.locator("input")
    pg.get_by_placeholder("Usuario").fill(usuario) if pg.get_by_placeholder("Usuario").count() else ins.nth(0).fill(usuario)
    pg.get_by_placeholder("Clave").fill(clave) if pg.get_by_placeholder("Clave").count() else ins.nth(1).fill(clave)
    pg.get_by_role("button", name="Ingresar").click()
    pg.locator(".eb-cuenta, :text('Coronel Castillo')").first.wait_for(timeout=40000)       # esperar a que carguen las cuentas
    pg.wait_for_timeout(1500)
    shot(pg, "21_web_cuentas")

    def ir(texto):
        loc = pg.locator(".eb-nav", has_text=texto)
        if loc.count():
            loc.first.click()
        else:
            pg.get_by_role("link", name=texto).first.click()
        pg.wait_for_timeout(1500)

    # ---- conversion
    ir("Conversión")
    pg.wait_for_selector("#mk-cv-monto", timeout=20000)
    pg.fill("#mk-cv-monto", "250")
    pg.get_by_role("button", name="Convertir").click()
    pg.wait_for_timeout(3500)
    shot(pg, "22_web_conversion")

    # ---- pago con QR
    ir("Pago QR")
    pg.wait_for_selector("text=Usar este QR", timeout=20000)
    pg.get_by_role("button", name="Usar este QR").first.click()
    pg.wait_for_selector("#mk-monto", timeout=20000)
    pg.fill("#mk-monto", "12.50")
    pg.wait_for_timeout(1500)
    pg.set_viewport_size({"width": 1280, "height": 1150})
    shot(pg, "23_web_pago_qr")
    pg.get_by_role("button", name="Revisar pago").click()
    pg.wait_for_selector("text=Confirmar y pagar", timeout=20000)
    pg.get_by_role("button", name="Confirmar y pagar").click()
    pg.wait_for_selector("text=Comprobante", timeout=30000)
    pg.wait_for_timeout(1500)
    pg.set_viewport_size({"width": 1280, "height": 1400})
    shot(pg, "24_web_comprobante")
    pg.set_viewport_size({"width": 1280, "height": 900})

    # ---- agencias
    ir("Agencias")
    pg.wait_for_selector(".leaflet-container", timeout=20000)
    pg.wait_for_timeout(2500)
    try:
        pg.get_by_role("button", name="Usar mi ubicación").click()
        pg.wait_for_timeout(1500)
        pg.locator(".mk-agencia, .mk-lista button, .mk-lista li").first.click()
    except Exception as e:
        print("  aviso agencias:", str(e)[:80])
    pg.wait_for_timeout(6000)
    shot(pg, "25_web_agencias")
    b.close()
print("listo", tg)
