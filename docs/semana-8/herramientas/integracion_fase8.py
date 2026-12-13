"""Fase 8: secuencia breve de validación integrada del producto terminado.

Reutiliza ``preparar`` (Fase 3), ``Navegacion`` (Fase 4B), las utilidades de avisos de Fase 5 y las
variantes consumidoras de Fase 6. Recorre, en una sola sesión de datos ficticios:
 1. Registro y selección del cliente, confirmación de PED-001 y descuento de existencias.
 2. Tarea creada desde el ícono real; avance desde el control del historial con la aplicación en segundo
    plano (Service y aviso); la notificación abre el historial con una sola MainActivity (Fase 5, I2).
 3. Cancelación desde el control del historial: estado terminal, existencias repuestas y sin acciones.
 4. Evento real ACTION_POWER_CONNECTED con la aplicación en segundo plano.
 5. Consulta del Content Provider desde la variante autorizada y denegación a la variante sin permiso.
 6. Enlace externo (Intent implícito VIEW) hacia el historial y apertura de la agenda (Intent explícito).
 7. Finalización del proceso en segundo plano y recuperación de los datos al volver desde el ícono.

Requiere el APK de VeterinariaApp compilado con ``-PdemostrarProgreso=true`` (latencia de 1,8 s en el
Service, para observarlo en segundo plano) y las APK de ``:consumidor-pedidos``.

Uso (con un límite de tiempo externo):
  timeout 900 python integracion_fase8.py --adb <adb> --serial emulator-5554 --apk <app-debug.apk> \
      --consumidor <consumidor-pedidos/build/outputs/apk> --salida <directorio>
"""
import argparse
import datetime
import json
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from supervivencia_proceso import PAQUETE, Dispositivo, leer_base  # noqa: E402
from navegacion_fase4b import Navegacion  # noqa: E402
from validacion_fase3 import PRINCIPAL, preparar  # noqa: E402
from validacion_fase4 import AGENDA  # noqa: E402
from servicio_fase5 import DETALLE, avisos, esperar_aviso, estados, pila_activa, servicio_activo  # noqa: E402
from consumo_fase6 import CLASE, CONSUMIDOR, apk, permiso_concedido  # noqa: E402

PERMISO_AVISOS = "android.permission.POST_NOTIFICATIONS"
GESTIONAR = "Actualizar o cancelar PED-001"


def existencias(base):
    return {nombre: unidades for nombre, _, unidades in base["productos"]}


def instrumentar(v, paquete, nombre, estado):
    salida = v.disp.shell(
        "am", "instrument", "-w", "-r", "-e", "class", CLASE, "-e", "pedido", "PED-001", "-e", "estado", estado,
        f"{paquete}.test/androidx.test.runner.AndroidJUnitRunner", permitir_error=True)
    with open(os.path.join(v.disp.salida, f"instrument-{nombre}.txt"), "w", encoding="utf-8", newline="\n") as archivo:
        archivo.write(salida)
    return salida


def abrir_gestion(v):
    """Abre el detalle con el control del historial (LazyColumn): ``buscar`` desplaza hasta el pedido."""
    v.pestana("Pedidos")
    v.disp.tocar(GESTIONAR)
    return v.esperar_superior(DETALLE) and v.disp.esperar("Pedido PED-001")


def ejecutar(v, api, consumidor):
    disp = v.disp
    # 1. Cliente, pedido y existencias.
    preparar(v)
    base = leer_base(disp)
    v.ok("Cliente registrado persistido", len(base["clientes"]) == 1)
    stock = existencias(base)
    v.ok("Existencias descontadas al confirmar PED-001",
         stock.get("Alimento gato senior") == 8 and stock.get("Pelota con cascabel para perros") == 14)
    v.ok("PED-001 persistido como CONFIRMADO", estados(disp) == {1: "CONFIRMADO"})

    # 2. Tarea desde el ícono; avance en segundo plano; notificación hacia el historial.
    v.ok("Tarea creada desde el ícono del lanzador", v.iniciar_en_frio("icono"))
    if api >= 33:
        disp.shell("pm", "grant", PAQUETE, PERMISO_AVISOS)
    v.ok("El control del historial abre el detalle", abrir_gestion(v))
    x1, y1, x2, y2 = disp.buscar("Pasar a «En preparación»")
    disp.shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    v.ok("Aplicación en segundo plano tras pulsar Inicio", not v.superior().startswith(PAQUETE))
    v.ok("Service en ejecución en segundo plano", servicio_activo(disp))
    v.ok("Aviso EN_PREPARACION generado automáticamente", esperar_aviso(disp, "PED-001: En preparación"))
    v.ok("Transición persistida", estados(disp).get(1) == "EN_PREPARACION")
    time.sleep(1)
    v.ok("Service detenido al terminar", not servicio_activo(disp))
    disp.shell("cmd", "statusbar", "expand-notifications")
    time.sleep(1.5)
    disp.tocar("PED-001: En preparación")
    v.ok("La notificación abre MainActivity", v.esperar_superior(PRINCIPAL, segundos=10))
    v.ok("Historial con el estado actualizado", disp.esperar("Historial de pedidos") and disp.esperar("Estado: En preparación"))
    time.sleep(1)
    pila = pila_activa(disp)
    v.datos["pila_tras_notificacion"] = pila
    v.ok("Una sola MainActivity tras la notificación (Fase 5, I2)", pila.count(PRINCIPAL) == 1)
    v.captura("historial-desde-la-notificacion")

    # 3. Cancelación desde el control del historial.
    v.ok("El control del historial abre el detalle de nuevo", abrir_gestion(v))
    disp.tocar("Cancelar pedido")
    v.ok("Estado Cancelado en el detalle", disp.esperar("Estado: Cancelado", segundos=10))
    v.ok("Cancelación persistida", estados(disp).get(1) == "CANCELADO")
    stock = existencias(leer_base(disp))
    v.ok("Existencias repuestas una vez", stock.get("Alimento gato senior") == 12 and stock.get("Pelota con cascabel para perros") == 15)
    v.atras()
    v.ok("Historial tras volver", v.esperar_superior(PRINCIPAL) and disp.esperar("Estado: Cancelado"))
    v.ok("Pedido cancelado sin acciones en el historial",
         disp.esperar("Estado final: el pedido no admite más cambios.") and not disp.contiene(GESTIONAR))
    v.captura("historial-pedido-cancelado")

    # 4. Receptor con un evento real del sistema.
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    time.sleep(1)
    antes = leer_base(disp)
    disp.ejecutar("emu", "power", "ac", "off")
    time.sleep(2)
    disp.ejecutar("emu", "power", "ac", "on")
    v.ok("Aviso del receptor tras conectar la alimentación", esperar_aviso(disp, "Alimentación conectada", segundos=15))
    v.ok("El receptor no modifica datos", leer_base(disp) == antes)
    v.ok("Avisos sin datos personales", all(d not in avisos(disp) for d in ("Cliente Ficticio", "example.cl")))

    # 5. Content Provider entre aplicaciones.
    for variante in ("autorizado", "sinPermiso"):
        disp.ejecutar("install", "-r", "-t", apk(consumidor, variante))
        disp.ejecutar("install", "-r", "-t", apk(consumidor, variante, prueba=True))
    autorizado, sin_permiso = f"{CONSUMIDOR}.autorizado", f"{CONSUMIDOR}.sinpermiso"
    v.ok("LEER_PEDIDOS solo para la variante autorizada",
         permiso_concedido(disp, autorizado) and not permiso_concedido(disp, sin_permiso))
    v.ok("Consumidor autorizado: PED-001 en estado CANCELADO (OK)",
         "OK (3 tests)" in instrumentar(v, autorizado, "autorizado", "CANCELADO"))
    v.ok("Consumidor sin permiso: denegación (OK)",
         "OK (3 tests)" in instrumentar(v, sin_permiso, "sin-permiso", "CANCELADO"))

    # 6. Enlace externo (implícito) y agenda (explícito).
    v.enviar_enlace()
    v.ok("El enlace externo abre el historial", v.historial_visible())
    time.sleep(1)
    v.ok("Una sola MainActivity tras el enlace", pila_activa(disp).count(PRINCIPAL) == 1)
    v.ok("La agenda se abre desde la pantalla principal", v.abrir_agenda())
    v.ok("Agenda visible", disp.esperar("Agenda", parcial=True))
    v.atras()
    v.ok("Vuelta a la pantalla principal", v.esperar_superior(PRINCIPAL))

    # 7. Finalización del proceso en segundo plano y recuperación.
    antes = leer_base(disp)
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    time.sleep(1.5)
    disp.shell("am", "kill", PAQUETE)
    limite = time.time() + 10
    while disp.pid() and time.time() < limite:
        time.sleep(0.5)
    v.ok("Proceso finalizado en segundo plano", disp.pid() == "")
    v.pulsar_icono()
    v.ok("Aplicación restaurada", v.esperar_superior(PRINCIPAL, segundos=15))
    v.pestana("Pedidos")
    v.ok("Pedido recuperado tras restaurar el proceso", disp.esperar("Estado: Cancelado"))
    v.ok("Datos persistidos idénticos tras restaurar", leer_base(disp) == antes)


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
    v.datos["inicio"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    api = int(disp.shell("getprop", "ro.build.version.sdk").strip())
    v.datos["dispositivo"] = {"avd": disp.shell("getprop", "ro.boot.qemu.avd_name").strip(), "api": api}
    disp.ejecutar("install", "-r", opciones.apk)
    try:
        ejecutar(v, api, opciones.consumidor)
    finally:
        disp.ejecutar("emu", "power", "ac", "on", permitir_error=True)
        disp.shell("cmd", "statusbar", "collapse", permitir_error=True)
        v.datos["fin"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
        v.datos["comprobaciones"] = v.resultados
        with open(os.path.join(opciones.salida, "resultado.json"), "w", encoding="utf-8", newline="\n") as archivo:
            json.dump(v.datos, archivo, ensure_ascii=False, indent=2)
    fallidas = [r for r in v.resultados if r["resultado"] != "aprobada"]
    print(f"{len(v.resultados) - len(fallidas)} aprobadas, {len(fallidas)} fallidas")
    return 1 if fallidas else 0


if __name__ == "__main__":
    sys.exit(main())
