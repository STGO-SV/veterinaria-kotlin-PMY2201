"""Fase 6: consulta del Content Provider de pedidos desde aplicaciones con identidad distinta.

Pasos:
1. Instala VeterinariaApp (debug), registra datos ficticios con ``preparar`` de Fase 3 (PED-001) y
   avanza PED-001 a «En preparación» desde el detalle (Service de Fase 5), con verificación en la base.
2. Instala las dos variantes de ``:consumidor-pedidos`` y sus APK de prueba: ``autorizado`` solicita
   ``LEER_PEDIDOS`` y está firmada con la misma clave de depuración; ``sinPermiso`` no lo solicita.
3. Ejecuta ``ConsultaExternaTest`` con ``am instrument`` en cada variante (UID propio) y una consulta
   con ``content query`` desde el usuario ``shell``, que tampoco tiene el permiso.

Uso (con un límite de tiempo externo):
  timeout 900 python consumo_fase6.py --adb <adb> --serial emulator-5554 --apk <app-debug.apk> \
      --consumidor <directorio de salidas APK de :consumidor-pedidos> --salida <directorio>
"""
import argparse
import datetime
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from supervivencia_proceso import PAQUETE, Dispositivo  # noqa: E402
from navegacion_fase4b import Navegacion  # noqa: E402
from validacion_fase3 import preparar  # noqa: E402
from servicio_fase5 import abrir_detalle, estados  # noqa: E402

PERMISO = f"{PAQUETE}.permission.LEER_PEDIDOS"
URI = f"content://{PAQUETE}.pedidos/pedidos"
CONSUMIDOR = f"{PAQUETE}.consumidor"
CLASE = f"{CONSUMIDOR}.ConsultaExternaTest"


def apk(base, variante, prueba=False):
    if prueba:
        return os.path.join(base, "androidTest", variante, "debug", f"consumidor-pedidos-{variante}-debug-androidTest.apk")
    return os.path.join(base, variante, "debug", f"consumidor-pedidos-{variante}-debug.apk")


def permiso_concedido(disp, paquete):
    texto = disp.shell("dumpsys", "package", paquete)
    return f"{PERMISO}: granted=true" in texto


def instrumentar(v, paquete, nombre):
    salida = v.disp.shell(
        "am", "instrument", "-w", "-r", "-e", "class", CLASE, "-e", "pedido", "PED-001",
        "-e", "estado", "EN_PREPARACION", f"{paquete}.test/androidx.test.runner.AndroidJUnitRunner",
        permitir_error=True)
    with open(os.path.join(v.salida, f"instrument-{nombre}.txt"), "w", encoding="utf-8", newline="\n") as archivo:
        archivo.write(salida)
    return salida


def ejecutar(v, consumidor):
    disp = v.disp
    preparar(v)
    disp.shell("pm", "grant", PAQUETE, "android.permission.POST_NOTIFICATIONS", permitir_error=True)
    v.ok("Detalle de PED-001 abierto", abrir_detalle(v))
    disp.tocar("Pasar a «En preparación»")
    v.ok("Estado actualizado en el detalle", disp.esperar("Estado: En preparación", segundos=10))
    v.ok("Estado EN_PREPARACION persistido en Room", estados(disp).get(1) == "EN_PREPARACION")
    v.captura("detalle-en-preparacion")

    for variante in ("autorizado", "sinPermiso"):
        disp.ejecutar("install", "-r", "-t", apk(consumidor, variante))
        disp.ejecutar("install", "-r", "-t", apk(consumidor, variante, prueba=True))
    autorizado, sin_permiso = f"{CONSUMIDOR}.autorizado", f"{CONSUMIDOR}.sinpermiso"
    v.ok("LEER_PEDIDOS concedido a la variante autorizada (misma firma)", permiso_concedido(disp, autorizado))
    v.ok("LEER_PEDIDOS no concedido a la variante sin permiso", not permiso_concedido(disp, sin_permiso))

    disp.shell("logcat", "-c")
    salida = instrumentar(v, autorizado, "autorizado")
    v.ok("Variante autorizada: consulta, pedido inexistente y rechazo de escritura (OK)", "OK (3 tests)" in salida)
    salida = instrumentar(v, sin_permiso, "sin-permiso")
    v.ok("Variante sin permiso: denegación de lectura y escritura (OK)", "OK (3 tests)" in salida)
    registro = disp.shell("logcat", "-d", "-s", "ConsultaExterna:I")
    with open(os.path.join(v.salida, "logcat-consulta-externa.txt"), "w", encoding="utf-8", newline="\n") as archivo:
        archivo.write(registro)
    v.ok("Consulta autorizada devolvió PED-001 en estado EN_PREPARACION", "[PED-001, EN_PREPARACION," in registro)

    # ``content`` escribe la denegación en stderr y ``Dispositivo.ejecutar`` solo captura stdout.
    shell = disp.shell(f"content query --uri {URI} 2>&1", permitir_error=True)
    v.datos["consulta_shell"] = shell.strip()
    v.ok("Usuario shell sin permiso: denegación", "SecurityException" in shell or "Permission Denial" in shell)


def main():
    parametros = argparse.ArgumentParser()
    parametros.add_argument("--adb", default="adb")
    parametros.add_argument("--serial", required=True)
    parametros.add_argument("--apk", required=True)
    parametros.add_argument("--consumidor", required=True)
    parametros.add_argument("--salida", required=True)
    opciones = parametros.parse_args()
    os.makedirs(opciones.salida, exist_ok=True)
    disp = Dispositivo(opciones.adb, opciones.serial, opciones.salida)
    v = Navegacion(disp, opciones.salida)
    v.salida = opciones.salida
    v.datos["inicio"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    api = int(disp.shell("getprop", "ro.build.version.sdk").strip())
    v.datos["dispositivo"] = {"avd": disp.shell("getprop", "ro.boot.qemu.avd_name").strip(), "api": api}
    disp.ejecutar("install", "-r", opciones.apk)
    ejecutar(v, opciones.consumidor)
    v.datos["fin"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    v.datos["comprobaciones"] = v.resultados
    with open(os.path.join(opciones.salida, "resultado.json"), "w", encoding="utf-8", newline="\n") as archivo:
        json.dump(v.datos, archivo, ensure_ascii=False, indent=2)
    fallidas = [r for r in v.resultados if r["resultado"] != "aprobada"]
    print(f"{len(v.resultados) - len(fallidas)} aprobadas, {len(fallidas)} fallidas")
    return 1 if fallidas else 0


if __name__ == "__main__":
    sys.exit(main())
