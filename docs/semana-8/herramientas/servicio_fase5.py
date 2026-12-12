"""Comprobación externa del Service de estados de pedidos y del receptor de alimentación (Fase 5).

Cubre lo que las pruebas instrumentadas no pueden acreditar desde el propio proceso:

1. Prepara datos ficticios con ``preparar`` de Fase 3 (cliente y pedido PED-001) y concede
   ``POST_NOTIFICATIONS`` (Android 13+).
2. Segundo plano: desde el detalle solicita «En preparación» y pulsa Inicio de inmediato. Con el APK
   compilado con ``-PdemostrarProgreso=true`` el Service espera 1,8 s antes de escribir, de modo que la
   transacción y el aviso ocurren con la aplicación ya en segundo plano.
3. Pulsa la notificación y comprueba que se abre el historial con el estado actualizado.
4. Permiso denegado: revoca ``POST_NOTIFICATIONS``, solicita «Listo para retiro», rechaza el diálogo
   del sistema y comprueba que la transición se persiste sin aviso y sin finalizar la aplicación.
5. Evento real: con la aplicación en segundo plano desconecta y reconecta la alimentación del emulador
   (``adb emu power ac``) y comprueba el aviso del receptor sin cambios en los datos comerciales.

Reutiliza ``Dispositivo``, ``preparar`` y ``Navegacion`` (inicio desde el ícono) de los procedimientos anteriores. Restablece la alimentación
al terminar. Ejecútese con un límite de tiempo externo (``docs/semana-8/herramientas/README.md``). Uso:

    python servicio_fase5.py --adb <adb> --serial emulator-5554 --apk app-debug.apk --salida <directorio>
"""

import argparse
import datetime
import json
import os
import re
import sqlite3
import sys
import tempfile
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from supervivencia_proceso import PAQUETE, Dispositivo, copiar_base, leer_base  # noqa: E402
from navegacion_fase4b import Navegacion  # noqa: E402
from validacion_fase3 import PRINCIPAL, preparar  # noqa: E402

DETALLE = f"{PAQUETE}/.DetallePedidoActivity"
SERVICIO = "ServicioEstadoPedidos"
PERMISO = "android.permission.POST_NOTIFICATIONS"


def estados(disp):
    """Estado persistido de cada pedido, leído de una copia de la base."""
    with tempfile.TemporaryDirectory(prefix="fase5-base-") as destino:
        copiar_base(disp, destino)
        conexion = sqlite3.connect(os.path.join(destino, "veterinaria.db"))
        try:
            return dict(conexion.execute("SELECT numero, estado FROM pedidos ORDER BY numero").fetchall())
        finally:
            conexion.close()


def avisos(disp):
    """Volcado de las notificaciones activas de la aplicación."""
    texto = disp.shell("dumpsys", "notification", "--noredact")
    bloques = texto.split("NotificationRecord(")
    return "\n".join(b for b in bloques[1:] if f"pkg={PAQUETE}" in b)


def esperar_aviso(disp, texto, segundos=10):
    limite = time.time() + segundos
    while time.time() < limite:
        if texto in avisos(disp):
            return True
        time.sleep(0.5)
    return False


def servicio_activo(disp):
    return SERVICIO in disp.shell("dumpsys", "activity", "services", PAQUETE)


def iniciar_como_lanzador(v):
    """Crea una tarea nueva pulsando el ícono en el lanzador, como lo haría un usuario.

    ``preparar`` de Fase 3 crea la tarea con ``am start -n`` (sin acción). Con esa raíz el Intent del
    ícono no coincide y el sistema apila otra MainActivity (lección de L8, Fase 4B); ``CLEAR_TASK`` no
    cambia la raíz registrada. ``Navegacion.iniciar_en_frio`` finaliza el proceso y exige una tarea
    nueva creada desde el ícono.
    """
    return v.iniciar_en_frio("icono")


def pila_activa(disp):
    """Activities de la aplicación que no se están cerrando (marcador ``f}``), de la superior a la inferior."""
    texto = disp.shell("dumpsys", "activity", "activities")
    return [c for c, f in re.findall(r"\* ActivityRecord\{\S+ \S+ (cl\.duoc\.veterinariaapp/\S+) t\d+( f\})?", texto) if not f]


def abrir_detalle(v):
    disp = v.disp
    disp.shell("cmd", "statusbar", "collapse", permitir_error=True)
    if v.superior() == DETALLE:
        return disp.esperar("Pedido PED-001")
    v.esperar_superior(PRINCIPAL, segundos=15)
    disp.pestana("Pedidos")
    disp.tocar("Abrir pedido PED-001")
    return v.esperar_superior(DETALLE) and disp.esperar("Pedido PED-001")


def ejecutar(v, api):
    disp = v.disp
    preparar(v)
    v.ok("Tarea iniciada con el Intent del lanzador", iniciar_como_lanzador(v))
    if api >= 33:
        disp.shell("pm", "grant", PAQUETE, PERMISO)
    comercial = leer_base(disp)

    # 2. Transición solicitada y completada con la aplicación en segundo plano.
    v.ok("Detalle de PED-001 abierto", abrir_detalle(v))
    v.ok("Estado inicial Confirmado", disp.esperar("Estado: Confirmado"))
    v.captura("detalle-confirmado")
    # Toque y pulsación de Inicio consecutivos: ``Dispositivo.tocar`` espera 1 s tras tocar.
    x1, y1, x2, y2 = disp.buscar("Pasar a «En preparación»")
    disp.shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    en_segundo_plano = not v.superior().startswith(PAQUETE)
    activo = servicio_activo(disp)
    v.datos["segundo_plano"] = {"superior_tras_inicio": v.superior(), "servicio_activo": activo}
    v.ok("Aplicación en segundo plano tras pulsar Inicio", en_segundo_plano)
    v.ok("Service en ejecución con la aplicación en segundo plano", activo)
    v.ok("Aviso EN_PREPARACION publicado", esperar_aviso(disp, "PED-001: En preparación"))
    v.ok("Transición persistida", estados(disp).get(1) == "EN_PREPARACION")
    time.sleep(1)
    v.ok("Service detenido al terminar", not servicio_activo(disp))
    v.ok("Aviso sin datos personales", all(d not in avisos(disp) for d in ("Cliente Ficticio", "example.cl")))
    disp.shell("cmd", "statusbar", "expand-notifications")
    time.sleep(1.5)
    v.captura("aviso-en-preparacion-en-segundo-plano")

    # 3. La notificación abre el historial.
    disp.tocar("PED-001: En preparación")
    v.ok("La notificación abre MainActivity", v.esperar_superior(PRINCIPAL, segundos=10))
    v.ok("Historial visible", disp.esperar("Historial de pedidos"))
    v.ok("Historial con el estado actualizado", disp.esperar("Estado: En preparación"))
    v.captura("historial-desde-la-notificacion")
    time.sleep(1)
    pila = pila_activa(disp)
    v.datos["pila_tras_notificacion"] = pila
    v.ok("Una sola MainActivity tras la notificación", pila.count(PRINCIPAL) == 1)

    # 4. Permiso denegado: la transición se aplica sin aviso.
    if api >= 33:
        disp.shell("pm", "revoke", PAQUETE, PERMISO)
        time.sleep(1)
        v.ok("Aplicación reabierta con el Intent del lanzador", iniciar_como_lanzador(v))
        v.ok("Detalle reabierto tras revocar el permiso", abrir_detalle(v))
        disp.tocar("Pasar a «Listo para retiro»")
        dialogo = disp.esperar("Don’t allow", segundos=8) or disp.esperar("Don't allow", segundos=2)
        v.ok("Diálogo de permiso del sistema mostrado", dialogo)
        v.captura("dialogo-permiso-notificaciones")
        rechazo = disp.buscar("Don’t allow", desplazar=False) or disp.buscar("Don't allow", desplazar=False)
        if rechazo:
            disp.shell("input", "tap", str((rechazo[0] + rechazo[2]) // 2), str((rechazo[1] + rechazo[3]) // 2))
        v.ok("Estado actualizado pese a la denegación", disp.esperar("Estado: Listo para retiro", segundos=10))
        v.ok("Transición persistida sin permiso", estados(disp).get(1) == "LISTO_PARA_RETIRO")
        time.sleep(1)
        v.ok("Sin aviso de LISTO_PARA_RETIRO", "PED-001: Listo para retiro" not in avisos(disp))
        v.ok("Aplicación en ejecución", v.superior() == DETALLE)
        v.captura("listo-para-retiro-sin-permiso")
        disp.shell("pm", "grant", PAQUETE, PERMISO)

    # 5. Evento real del sistema con la aplicación en segundo plano.
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    time.sleep(1)
    v.ok("Proceso vivo en segundo plano", bool(disp.pid()))
    antes = leer_base(disp)
    disp.ejecutar("emu", "power", "ac", "off")
    time.sleep(2)
    disp.ejecutar("emu", "power", "ac", "on")
    v.ok("Aviso del receptor tras conectar la alimentación", esperar_aviso(disp, "Alimentación conectada", segundos=15))
    disp.shell("cmd", "statusbar", "expand-notifications")
    time.sleep(1.5)
    v.captura("aviso-alimentacion-conectada")
    disp.shell("cmd", "statusbar", "collapse", permitir_error=True)
    v.ok("El receptor no modifica datos comerciales", leer_base(disp) == antes)
    final = leer_base(disp)
    v.ok("Datos comerciales sin cambios (salvo el estado)", final == comercial)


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
    v.datos["inicio"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    api = int(disp.shell("getprop", "ro.build.version.sdk").strip())
    v.datos["dispositivo"] = {"avd": disp.shell("getprop", "ro.boot.qemu.avd_name").strip(), "api": api}
    disp.ejecutar("install", "-r", opciones.apk)
    try:
        ejecutar(v, api)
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
