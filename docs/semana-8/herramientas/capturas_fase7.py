"""Fase 7: capturas representativas de la interfaz en configuraciones de responsividad.

Registra datos ficticios con ``preparar`` de Fase 3 (PED-001 y un artículo en el carrito) y captura:
pantalla principal, historial, cantidad no válida en el carrito, historial en horizontal (dos paneles),
historial con fuente al 200 % y pantalla principal en tema oscuro. Restablece orientación, fuente y tema
al terminar. No es una matriz de configuraciones: una captura por condición.

Uso (con un límite de tiempo externo):
  timeout 600 python capturas_fase7.py --adb <adb> --serial emulator-5554 --apk <app-debug.apk> --salida <dir>
"""
import argparse
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from supervivencia_proceso import Dispositivo  # noqa: E402
from navegacion_fase4b import Navegacion  # noqa: E402
from validacion_fase3 import preparar  # noqa: E402


def configurar(disp, rotacion=0, fuente="1.0", oscuro=False):
    disp.shell("settings", "put", "system", "accelerometer_rotation", "0")
    disp.shell("settings", "put", "system", "user_rotation", str(rotacion))
    disp.shell("settings", "put", "system", "font_scale", fuente)
    disp.shell("cmd", "uimode", "night", "yes" if oscuro else "no")
    time.sleep(3)


def ejecutar(v):
    disp = v.disp
    configurar(disp)
    preparar(v)
    v.pestana("Clientes")
    v.ok("Logotipo y descripción visibles", disp.buscar(descripcion="Logotipo de VeterinariaApp", desplazar=False)
         and disp.esperar("Gestiona clientes", parcial=True))
    v.captura("principal")
    v.pestana("Pedidos")
    disp.desplazar(abajo=True)
    v.ok("Historial con acceso a actualizar o cancelar", disp.esperar("Actualizar o cancelar PED-001"))
    v.captura("historial")
    v.pestana("Carrito")
    disp.tocar("Cantidad")
    disp.shell("input", "keyevent", "KEYCODE_MOVE_END")
    disp.shell("input", "keyevent", "KEYCODE_DEL")
    disp.shell("input", "text", "0")
    disp.ocultar_teclado()
    v.ok("Mensaje de cantidad no válida en tiempo real", disp.esperar("Ingresa una cantidad de 1 a 100 unidades por artículo."))
    v.captura("carrito-cantidad-no-valida")
    configurar(disp, rotacion=1)
    v.pestana("Pedidos")
    v.ok("Historial en horizontal", disp.esperar("Historial de pedidos"))
    v.captura("historial-horizontal")
    configurar(disp, fuente="2.0")
    v.pestana("Pedidos")
    disp.desplazar(abajo=True)
    v.ok("Historial con fuente al 200 %", disp.esperar("PED-001"))
    v.captura("historial-fuente-200")
    configurar(disp, oscuro=True)
    v.pestana("Clientes")
    v.ok("Pantalla principal en tema oscuro", disp.esperar("Gestiona clientes", parcial=True))
    v.captura("principal-oscuro")


def main():
    parametros = argparse.ArgumentParser()
    parametros.add_argument("--adb", default="adb")
    parametros.add_argument("--serial", required=True)
    parametros.add_argument("--apk", required=True)
    parametros.add_argument("--salida", required=True)
    opciones = parametros.parse_args()
    os.makedirs(opciones.salida, exist_ok=True)
    disp = Dispositivo(opciones.adb, opciones.serial, opciones.salida)
    v = Navegacion(disp, opciones.salida)
    disp.ejecutar("install", "-r", opciones.apk)
    try:
        ejecutar(v)
    finally:
        configurar(disp)
    fallidas = [r for r in v.resultados if r["resultado"] != "aprobada"]
    print(f"{len(v.resultados) - len(fallidas)} aprobadas, {len(fallidas)} fallidas")
    return 1 if fallidas else 0


if __name__ == "__main__":
    sys.exit(main())
