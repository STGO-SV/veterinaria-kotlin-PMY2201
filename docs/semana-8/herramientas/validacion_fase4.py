"""Comprobación externa de la agenda veterinaria y de la apertura del historial por URI (Fase 4).

Procedimiento complementario de ``validacion_fase3.py`` (que no se modifica). Ejecuta sobre un
emulador, con la configuración productiva (APK debug sin latencia de demostración y base
``veterinaria.db``), el procedimiento documentado en ``docs/semana-8/fase-4/validacion-fase-4.md``.
Las solicitudes externas se emiten desde el proceso ``shell`` de ADB y la interfaz se opera con
``input`` y ``uiautomator``:

1. Instala el APK, borra los datos (entorno controlado) y prepara los datos comerciales de Fase 3:
   un cliente ficticio seleccionado, el pedido PED-001 y un carrito pendiente.
2. Intenta abrir directamente ``AgendaActivity`` (no exportada) y la abre desde MainActivity.
3. Registra citas con los selectores reales de cliente, fecha y hora; intenta un intervalo
   incompatible; reprograma, cancela y atiende citas con confirmación; consulta el historial.
4. Recrea AgendaActivity (rotación, tema oscuro, fuente ampliada) con un borrador abierto.
5. Envía ``veterinariaapp://pedidos`` con AgendaActivity visible, con DetallePedidoActivity visible,
   con la aplicación en segundo plano, de forma consecutiva y con la aplicación cerrada; envía una
   URI no admitida con la agenda visible y comprueba el botón Atrás.
6. Finaliza el proceso con ``am kill`` con la agenda abierta, registra los PID, lo reinicia con el
   Intent del lanzador sin borrar datos y recupera la tarea, las citas y sus estados; vuelve a finalizarlo con la agenda abierta y envía el
   enlace, que debe mostrar el historial en un proceso nuevo.
7. Compara la base comercial con la inicial y busca en el Logcat del UID de la aplicación los datos
   ficticios ingresados.

Los horarios se calculan a partir de la hora del dispositivo en America/Santiago; la cita que se
atiende comienza en el siguiente múltiplo de cinco minutos (al menos tres minutos después), por lo que
el procedimiento espera su hora de inicio. Los ajustes del sistema que modifica se restablecen al
terminar, incluso ante errores. No envía información a terceros. Uso:

    python validacion_fase4.py --adb <adb> --serial emulator-5554 --apk app-debug.apk --salida <directorio>
"""

import argparse
import datetime
import json
import os
import sqlite3
import sys
import tempfile
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from supervivencia_proceso import Dispositivo, PAQUETE, copiar_base  # noqa: E402
from validacion_fase3 import (CLIENTE, CORREO, DETALLE, ENLACE, PRINCIPAL, Validacion, ajustes,  # noqa: E402
                              preparar, restablecer)

AGENDA = f"{PAQUETE}/.AgendaActivity"
RECEPTOR = f"{PAQUETE}/.EnlaceExternoActivity"
OPCION_CLIENTE = f"{CLIENTE} ({CORREO})"
# Valores ficticios sin tildes: ``input text`` de ADB no admite caracteres fuera de ASCII.
MASCOTAS = {"atender": "Toby", "reprogramar": "Luna", "conflicto": "Milo", "cancelar": "Kira"}
MOTIVO = "Control anual"
OBSERVACION = "Observacion ficticia de prueba"
ZONA = "America/Santiago"
# Intent que emite el ícono del lanzador: MAIN/LAUNCHER con NEW_TASK | RESET_TASK_IF_NEEDED.
LANZADOR = ("-f", "0x10200000", "-n", PRINCIPAL, "-a", "android.intent.action.MAIN",
            "-c", "android.intent.category.LAUNCHER")


def leer_todo(disp):
    """Tablas comerciales (como en Fase 2 y 3) y tabla ``citas``, leídas de una copia temporal."""
    with tempfile.TemporaryDirectory(prefix="fase4-base-") as destino:
        comercial = copiar_base(disp, destino)
        conexion = sqlite3.connect(os.path.join(destino, "veterinaria.db"))
        try:
            tablas = [f[0] for f in conexion.execute("SELECT name FROM sqlite_master WHERE type = 'table'")]
            citas = conexion.execute(
                "SELECT id, cliente_id, mascota, motivo, inicio, duracion_minutos, estado, observaciones FROM citas ORDER BY id"
            ).fetchall() if "citas" in tablas else None
            version = conexion.execute("PRAGMA user_version").fetchone()[0]
        finally:
            conexion.close()
    return comercial, citas, version


class Agenda(Validacion):
    """Operaciones de la agenda mediante uiautomator."""

    def epoch(self, local):
        """Instante (ms) de una fecha y hora local de Santiago, calculado por el dispositivo."""
        texto = self.disp.shell("sh", "-c", f"'TZ={ZONA} date -d \"{local:%Y-%m-%d %H:%M:%S}\" +%s'").strip()
        return int(texto) * 1000

    def ahora_local(self):
        return datetime.datetime.strptime(
            self.disp.shell("sh", "-c", f"'TZ={ZONA} date +%Y-%m-%dT%H:%M:%S'").strip(), "%Y-%m-%dT%H:%M:%S")

    def tocar_limites(self, limites):
        x1, y1, x2, y2 = limites
        self.disp.shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
        time.sleep(1.0)

    def elegir_fecha(self, fecha):
        disp = self.disp
        disp.tocar("Elegir fecha")
        time.sleep(1)
        hoy = self.ahora_local().date()
        if (fecha.year, fecha.month) != (hoy.year, hoy.month):
            disp.tocar(descripcion="Change to next month")
            time.sleep(1)
        celda = disp.buscar(texto=f"{fecha:%B} {fecha.day}, {fecha.year}", parcial=True, desplazar=False)
        if celda is None:
            raise RuntimeError(f"No se encontró el día {fecha} en el selector")
        self.tocar_limites(celda)
        disp.tocar("Aceptar")

    def elegir_hora(self, hora, minuto):
        """Selector en modo reloj: hora y luego minutos (múltiplos de cinco)."""
        disp = self.disp
        disp.tocar("Elegir hora")
        time.sleep(1)
        if disp.buscar("Elegir en el reloj", desplazar=False):
            disp.tocar("Elegir en el reloj")
            time.sleep(1)
        for descripcion in (f"{hora} hours", f"{minuto} minutes"):
            limites = disp.buscar(descripcion=descripcion, desplazar=False, ultimo=True)
            if limites is None:
                raise RuntimeError(f"No se encontró {descripcion!r} en el selector de hora")
            self.tocar_limites(limites)
        disp.tocar("Aceptar")

    def abrir_formulario(self):
        self.disp.tocar("Nueva cita")
        return self.disp.esperar("Nombre de la mascota")

    def elegir_cliente(self):
        disp = self.disp
        disp.tocar("Cliente")
        time.sleep(1)
        opcion = disp.buscar(OPCION_CLIENTE, desplazar=False, ultimo=True)
        if opcion is None:
            raise RuntimeError("No se encontró la opción del cliente")
        self.tocar_limites(opcion)

    def boton_guardar(self, texto="Registrar cita"):
        disp = self.disp
        for _ in range(2):
            disp.desplazar()
        limites = disp.buscar(texto, desplazar=False, ultimo=True)
        self.tocar_limites(limites)

    def completar(self, mascota, inicio, duracion, observaciones=None):
        disp = self.disp
        self.elegir_cliente()
        disp.escribir("Nombre de la mascota", mascota)
        disp.escribir("Motivo de la consulta", MOTIVO)
        if observaciones:
            disp.escribir("Observaciones (opcional)", observaciones)
        disp.ocultar_teclado()
        for _ in range(4):
            disp.desplazar(abajo=False)
        self.elegir_fecha(inicio.date())
        self.elegir_hora(inicio.hour, inicio.minute)
        disp.tocar(f"{duracion} min")

    def registrar(self, mascota, inicio, duracion, observaciones=None):
        self.abrir_formulario()
        self.completar(mascota, inicio, duracion, observaciones)
        self.boton_guardar()
        return self.disp.esperar(f"Cita de {mascota} registrada.", segundos=10)

    def accion(self, mascota, boton, intentos=8):
        """Toca ``boton`` dentro de la tarjeta de ``mascota`` (el primero bajo su encabezado)."""
        disp = self.disp
        for _ in range(4):
            disp.desplazar(abajo=False)
        nombres = set(MASCOTAS.values())
        for _ in range(intentos):
            nodos = list(disp.nodos())
            encabezado = [l for t, _, l in nodos if t == mascota]
            if encabezado:
                y = encabezado[0][1]
                siguientes = [l[1] for t, _, l in nodos if t in nombres and t != mascota and l[1] > y]
                limite = min(siguientes) if siguientes else 10 ** 6
                botones = [l for t, _, l in nodos if t == boton and y < l[1] < limite]
                if botones:
                    self.tocar_limites(min(botones, key=lambda l: l[1]))
                    return True
            disp.desplazar()
        return False


def main():
    parametros = argparse.ArgumentParser()
    parametros.add_argument("--adb", default="adb")
    parametros.add_argument("--serial", required=True)
    parametros.add_argument("--apk", required=True)
    parametros.add_argument("--salida", required=True)
    opciones = parametros.parse_args()
    os.makedirs(opciones.salida, exist_ok=True)
    disp = Dispositivo(opciones.adb, opciones.serial, opciones.salida)
    v = Agenda(disp, opciones.salida)
    v.datos["inicio"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    v.datos["dispositivo"] = {
        clave: disp.shell("getprop", propiedad).strip() for clave, propiedad in {
            "modelo": "ro.product.model", "android": "ro.build.version.release", "api": "ro.build.version.sdk",
            "avd": "ro.boot.qemu.avd_name", "huella": "ro.build.fingerprint", "zona": "persist.sys.timezone"}.items()
    }
    v.datos["identidad_shell"] = disp.shell("id").strip()
    originales = ajustes(disp)
    v.datos["ajustes_originales"] = originales
    disp.ejecutar("install", "-r", opciones.apk)
    try:
        ejecutar(v)
    finally:
        restablecer(disp, originales)
        v.datos["ajustes_finales"] = ajustes(disp)
    v.ok("Ajustes del sistema restablecidos", v.datos["ajustes_finales"] == originales)

    v.datos["fin"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    v.datos["comprobaciones"] = v.resultados
    with open(os.path.join(opciones.salida, "resultado.json"), "w", encoding="utf-8", newline="\n") as archivo:
        json.dump(v.datos, archivo, ensure_ascii=False, indent=2)
    fallidas = [r for r in v.resultados if r["resultado"] != "aprobada"]
    print(f"{len(v.resultados) - len(fallidas)} aprobadas, {len(fallidas)} fallidas")
    return 1 if fallidas else 0


def finalizar_proceso(disp, intentos=10):
    """Pasa la aplicación a segundo plano y la finaliza con ``am kill``.

    ``am kill`` solo finaliza procesos que el sistema ya considera en segundo plano; tras pulsar Inicio,
    la transición puede tardar en completarse, sobre todo en un emulador con carga. Por eso la orden se
    repite, con un intervalo de un segundo, hasta que no quede proceso o se agoten los intentos.
    Devuelve el número de órdenes enviadas.
    """
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    time.sleep(2)
    for intento in range(1, intentos + 1):
        disp.shell("am", "kill", PAQUETE)
        time.sleep(1)
        if disp.pid() == "":
            return intento
    return intentos


def pila_estable(v, condicion, segundos=10):
    """Componentes de la pila cuando cumplen ``condicion`` o, si no ocurre en el plazo, los últimos leídos.

    ``am start -W`` retorna cuando termina el receptor del enlace, antes de que el sistema complete el
    reenvío a MainActivity y finalice las Activities que tenía encima.
    """
    limite = time.time() + segundos
    componentes = [c for c, _ in v.pila()]
    while not condicion(componentes) and time.time() < limite:
        time.sleep(0.5)
        componentes = [c for c, _ in v.pila()]
    return componentes


def ejecutar(v):
    disp = v.disp
    disp.shell("settings", "put", "system", "accelerometer_rotation", "0")
    disp.shell("settings", "put", "system", "user_rotation", "0")
    disp.shell("logcat", "-c", permitir_error=True)
    preparar(v)
    # La preparación heredada abre MainActivity con ``am start -n`` (sin acción). Se reinicia con el
    # Intent del lanzador para que la raíz de la tarea sea la que crea el ícono, como en el uso real:
    # una raíz distinta cambia la forma en que el sistema restaura la tarea tras finalizar el proceso.
    disp.shell("am", "force-stop", PAQUETE)
    v.datos["inicio_desde_lanzador"] = v.am_start(*LANZADOR).strip()
    time.sleep(2)
    comercial_inicial, citas, version = leer_todo(disp)
    v.datos["base_inicial"] = comercial_inicial
    v.datos["version_esquema"] = version
    v.ok("Esquema Room versión 2 con la tabla citas vacía", version == 2 and citas == [])

    # Horarios relativos a la hora del dispositivo en Santiago.
    ahora = v.ahora_local()
    base = ahora.replace(second=0, microsecond=0) + datetime.timedelta(minutes=3)
    base += datetime.timedelta(minutes=(5 - base.minute % 5) % 5)
    plan = {
        "atender": (base, 15),
        "reprogramar": (base + datetime.timedelta(minutes=60), 30),
        "conflicto": (base + datetime.timedelta(minutes=75), 30),
        "reprogramada": (base + datetime.timedelta(minutes=120), 45),
        "cancelar": (base + datetime.timedelta(minutes=200), 30),
    }
    v.datos["hora_local_inicio"] = ahora.isoformat()
    v.datos["plan"] = {clave: [inicio.isoformat(), minutos] for clave, (inicio, minutos) in plan.items()}

    # --- 12. Apertura externa directa de AgendaActivity ---
    salida = v.am_start("-n", AGENDA)
    v.datos["agenda_directa"] = salida.strip()
    v.ok("F12 AgendaActivity rechaza la apertura externa directa",
         ("Permission Denial" in salida or "not exported" in salida) and v.superior() != AGENDA)
    paquete = disp.shell("dumpsys", "package", PAQUETE)
    v.datos["dumpsys_package_extracto"] = [l.strip() for l in paquete.splitlines() if "Activity" in l and PAQUETE in l][:12]

    # --- 1. Apertura de AgendaActivity desde MainActivity ---
    v.esperar_superior(PRINCIPAL)
    disp.pestana("Agenda")
    v.ok("F01 La sección Agenda ofrece abrir la agenda", disp.contiene("Abrir agenda"))
    v.captura("seccion-agenda")
    disp.tocar("Abrir agenda")
    v.ok("F01 Se abre AgendaActivity", v.esperar_superior(AGENDA))
    v.datos["pila_con_agenda"] = v.pila()
    v.ok("F01 Estado vacío", disp.esperar("Todavía no hay citas registradas."))
    v.captura("agenda-vacia")

    # --- 2 y 3. Cliente existente (preparado) y registro de citas ---
    v.abrir_formulario()
    v.captura("formulario-nueva-cita")
    v.boton_guardar()
    for _ in range(4):
        disp.desplazar(abajo=False)
    # El cliente seleccionado en la sección Clientes se propone como valor inicial; no se modifica.
    v.ok("F03 Cliente seleccionado propuesto como valor inicial", disp.esperar(OPCION_CLIENTE))
    v.ok("F03 Validación: mascota obligatoria",
         disp.contiene("Ingresa el nombre de la mascota (hasta 40 caracteres, con al menos una letra)."))
    v.captura("formulario-validaciones")
    v.ok("F03 Sin citas tras el intento inválido", leer_todo(disp)[1] == [])
    inicio, minutos = plan["atender"]
    v.completar(MASCOTAS["atender"], inicio, minutos)
    v.boton_guardar()
    v.ok("F03 Cita para atender registrada", disp.esperar(f"Cita de {MASCOTAS['atender']} registrada.", segundos=10))
    inicio, minutos = plan["reprogramar"]
    v.ok("F03 Cita para reprogramar registrada", v.registrar(MASCOTAS["reprogramar"], inicio, minutos, OBSERVACION))
    inicio, minutos = plan["cancelar"]
    v.ok("F03 Cita para cancelar registrada", v.registrar(MASCOTAS["cancelar"], inicio, minutos))
    for _ in range(4):
        disp.desplazar(abajo=False)
    v.captura("listado-citas")
    citas = leer_todo(disp)[1]
    v.datos["citas_registradas"] = citas
    esperado = sorted((MASCOTAS[c], v.epoch(plan[c][0]), plan[c][1], "PROGRAMADA") for c in ("atender", "reprogramar", "cancelar"))
    v.ok("F03 Tres citas programadas con los horarios elegidos", sorted((c[2], c[4], c[5], c[6]) for c in citas) == esperado)

    # --- 4. Intervalo incompatible ---
    inicio, minutos = plan["conflicto"]
    v.abrir_formulario()
    v.completar(MASCOTAS["conflicto"], inicio, minutos)
    v.ok("F04 Aviso previo de horario ocupado",
         disp.contiene("El horario se superpone con otra cita programada. Elige otra hora o duración."))
    v.boton_guardar()
    v.ok("F04 Rechazo del intervalo incompatible",
         disp.esperar(f"se superpone con la cita programada de {MASCOTAS['reprogramar']}", parcial=True, segundos=10))
    v.captura("cita-incompatible-rechazada")
    v.ok("F04 El formulario conserva los datos", disp.contiene(MASCOTAS["conflicto"]))
    v.ok("F04 Sin cita adicional", len(leer_todo(disp)[1]) == 3)
    v.boton_guardar("Descartar")

    # --- 5. Reprogramación ---
    v.ok("F05 Acción Reprogramar disponible", v.accion(MASCOTAS["reprogramar"], "Reprogramar"))
    v.ok("F05 Formulario de reprogramación", disp.esperar("Reprogramar cita"))
    inicio, minutos = plan["reprogramada"]
    v.elegir_fecha(inicio.date())
    v.elegir_hora(inicio.hour, inicio.minute)
    disp.tocar(f"{minutos} min")
    v.captura("reprogramacion")
    v.boton_guardar("Guardar nuevo horario")
    v.ok("F05 Cita reprogramada", disp.esperar(f"Cita de {MASCOTAS['reprogramar']} reprogramada.", segundos=10))

    # --- 6. Cancelación con confirmación ---
    v.ok("F06 Acción Cancelar disponible", v.accion(MASCOTAS["cancelar"], "Cancelar cita"))
    v.ok("F06 Solicita confirmación", disp.esperar("¿Cancelar la cita?"))
    v.captura("cancelacion-confirmacion")
    disp.tocar("Cancelar cita")
    v.ok("F06 Cita cancelada", disp.esperar(f"Cita de {MASCOTAS['cancelar']} cancelada.", segundos=10))
    v.captura("cancelacion-confirmada")

    # --- Atención: se espera la hora de inicio de la cita ---
    restante = v.epoch(plan["atender"][0]) / 1000 - int(disp.shell("date", "+%s").strip())
    v.datos["espera_atencion_segundos"] = max(0, restante)
    if restante > 0:
        time.sleep(restante + 2)
    atendible = False
    limite = time.time() + 90
    while time.time() < limite and not atendible:
        atendible = v.accion(MASCOTAS["atender"], "Marcar atendida", intentos=2)
        if not atendible:
            time.sleep(10)
    v.ok("F07 Acción de atención disponible desde la hora de inicio", atendible)
    v.ok("F07 Solicita confirmación de atención", disp.esperar("¿Marcar la cita como atendida?"))
    v.captura("atencion-confirmacion")
    disp.tocar("Marcar atendida")
    v.ok("F07 Cita atendida", disp.esperar(f"Cita de {MASCOTAS['atender']} registrada como atendida.", segundos=10))

    # --- 7. Historial ---
    disp.tocar("Atendidas")
    v.ok("F07 Filtro Atendidas muestra la cita", disp.esperar(MASCOTAS["atender"]) and disp.contiene("Estado: Atendida"))
    v.captura("historial-atendidas")
    disp.tocar("Canceladas")
    v.ok("F07 Filtro Canceladas muestra la cita", disp.esperar(MASCOTAS["cancelar"]) and disp.contiene("Estado: Cancelada"))
    v.captura("historial-canceladas")
    disp.tocar("Todas")
    for _ in range(4):
        disp.desplazar(abajo=False)
    v.captura("listado-todas-tema-claro")
    estados = {c[2]: c[6] for c in leer_todo(disp)[1]}
    v.datos["estados_tras_operaciones"] = estados
    v.ok("F07 Estados persistidos", estados == {MASCOTAS["atender"]: "ATENDIDA", MASCOTAS["reprogramar"]: "PROGRAMADA",
                                                MASCOTAS["cancelar"]: "CANCELADA"})

    # --- 8. Recreación con un borrador abierto ---
    pid = disp.pid()
    v.abrir_formulario()
    disp.escribir("Nombre de la mascota", "Borrador")
    disp.ocultar_teclado()
    disp.shell("settings", "put", "system", "user_rotation", "1")
    time.sleep(3)
    v.ok("F08 Rotación: AgendaActivity conserva el borrador", v.superior() == AGENDA and disp.contiene("Borrador"))
    v.captura("formulario-horizontal")
    disp.shell("settings", "put", "system", "user_rotation", "0")
    time.sleep(3)
    v.boton_guardar("Descartar")
    disp.shell("cmd", "uimode", "night", "yes")
    time.sleep(3)
    v.ok("F08 Tema oscuro: se conservan las citas", v.superior() == AGENDA and disp.contiene(MASCOTAS["reprogramar"]))
    for _ in range(4):
        disp.desplazar(abajo=False)
    v.captura("listado-tema-oscuro")
    disp.shell("cmd", "uimode", "night", "no")
    time.sleep(3)
    disp.shell("settings", "put", "system", "font_scale", "1.5")
    time.sleep(3)
    v.ok("F08 Fuente ampliada: se conservan las citas", v.superior() == AGENDA and disp.contiene(MASCOTAS["reprogramar"]))
    for _ in range(4):
        disp.desplazar(abajo=False)
    v.captura("listado-fuente-ampliada")
    fuente = v.datos["ajustes_originales"]["font_scale"]
    disp.shell("settings", "put", "system", "font_scale", fuente if fuente not in ("null", "") else "1.0")
    time.sleep(3)
    v.ok("F08 Recreaciones sin reiniciar el proceso", disp.pid() == pid)

    # --- 13. URI con AgendaActivity visible ---
    v.ok("F13 AgendaActivity visible antes del enlace", v.superior() == AGENDA)
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE, "--es", "cl.duoc.veterinariaapp.extra.ID_PEDIDO", "PED-001")
    v.ok("F13 El enlace muestra el historial en MainActivity",
         v.esperar_superior(PRINCIPAL) and disp.esperar("Historial de pedidos") and disp.contiene("Abrir pedido PED-001"))
    componentes = pila_estable(v, lambda c: AGENDA not in c and RECEPTOR not in c)
    v.datos["enlace_con_agenda"] = {"salida": salida.strip(), "superior": v.superior(), "pila": v.pila()}
    v.ok("F13 La agenda se cierra y queda una sola MainActivity", AGENDA not in componentes and componentes.count(PRINCIPAL) == 1)
    v.ok("F13 El receptor no queda en la pila", RECEPTOR not in componentes)
    v.ok("F13 Mismo proceso", disp.pid() == pid)
    v.captura("enlace-con-agenda-visible")
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE)
    componentes = pila_estable(v, lambda c: RECEPTOR not in c and c.count(PRINCIPAL) == 1)
    v.ok("F13 Enlace consecutivo sin duplicar MainActivity",
         disp.esperar("Historial de pedidos") and componentes.count(PRINCIPAL) == 1 and RECEPTOR not in componentes)

    # Botón Atrás tras el enlace: la agenda no reaparece y la tarea pasa a segundo plano.
    disp.shell("input", "keyevent", "KEYCODE_BACK")
    time.sleep(2)
    v.datos["atras_tras_enlace"] = {"superior": v.superior(), "pila": v.pila(), "pid": disp.pid()}
    v.ok("F13 Atrás no regresa a la agenda cerrada", v.superior() not in (AGENDA, DETALLE))

    # Aplicación en segundo plano.
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE)
    v.ok("F13 Enlace con la aplicación en segundo plano",
         v.esperar_superior(PRINCIPAL) and disp.esperar("Historial de pedidos")
         and pila_estable(v, lambda c: RECEPTOR not in c and c.count(PRINCIPAL) == 1).count(PRINCIPAL) == 1)

    # --- 14. URI con DetallePedidoActivity visible ---
    disp.tocar("Abrir pedido PED-001")
    v.ok("F14 DetallePedidoActivity visible", v.esperar_superior(DETALLE) and disp.esperar("Pedido PED-001"))
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE)
    historial = v.esperar_superior(PRINCIPAL) and disp.esperar("Historial de pedidos")
    componentes = pila_estable(v, lambda c: DETALLE not in c and RECEPTOR not in c)
    v.datos["enlace_con_detalle"] = {"salida": salida.strip(), "superior": v.superior(), "pila": v.pila()}
    v.ok("F14 El enlace muestra el historial y cierra el detalle",
         historial and DETALLE not in componentes and RECEPTOR not in componentes and componentes.count(PRINCIPAL) == 1)
    v.captura("enlace-con-detalle-visible")

    # --- 15. URI no admitida con la agenda visible ---
    disp.pestana("Agenda")
    disp.tocar("Abrir agenda")
    v.esperar_superior(AGENDA)
    antes = leer_todo(disp)
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", "veterinariaapp://pedidos?accion=cancelar&cita=1",
                        "--es", "accion", "cancelar_cita")
    v.datos["enlace_invalido_con_agenda"] = salida.strip()
    v.ok("F15 URI no admitida: aviso en MainActivity", v.esperar_superior(PRINCIPAL) and disp.esperar("Enlace no admitido"))
    v.captura("enlace-invalido-con-agenda")
    disp.tocar("Entendido")
    v.ok("F15 Sin mutaciones por la URI no admitida", leer_todo(disp) == antes)

    # Aplicación cerrada.
    disp.shell("am", "force-stop", PAQUETE)
    time.sleep(1)
    v.ok("F13 Aplicación cerrada antes del enlace", disp.pid() == "")
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE)
    v.ok("F13 Enlace con la aplicación cerrada muestra el historial",
         v.esperar_superior(PRINCIPAL) and disp.esperar("Historial de pedidos"))

    # --- 9 y 10. Finalización del proceso con la agenda abierta y recuperación ---
    # El enlace con la aplicación cerrada (F13) creó la tarea desde el enlace. Con esa raíz, el sistema
    # agrega otra MainActivity al reiniciar desde el ícono tras finalizar el proceso (limitación L8 del
    # diseño). Se vuelve a abrir desde el ícono para comprobar la restauración que obtiene el usuario.
    disp.shell("am", "force-stop", PAQUETE)
    v.am_start(*LANZADOR)
    time.sleep(2)
    v.datos["pila_antes_de_finalizar"] = v.pila()
    disp.pestana("Agenda")
    disp.tocar("Abrir agenda")
    v.ok("F09 AgendaActivity abierta antes de finalizar", v.esperar_superior(AGENDA))
    base_antes = leer_todo(disp)
    pid_inicial = disp.pid()
    v.datos["pid_antes_de_finalizar"] = pid_inicial
    v.datos["ordenes_am_kill"] = finalizar_proceso(disp)
    v.datos["pid_tras_finalizar"] = disp.pid()
    v.ok("F09 Proceso finalizado con am kill", disp.pid() == "")
    v.ok("F09 Ningún proceso del paquete", disp.shell("ps", "-A", "-o", "PID,NAME", permitir_error=True).count(PAQUETE) == 0)
    salida = v.am_start(*LANZADOR)
    v.datos["reinicio"] = salida.strip()
    pid_final = disp.pid()
    v.datos["pid_tras_reinicio"] = pid_final
    v.ok("F09 Nueva instancia del proceso", pid_final != "" and pid_final != pid_inicial)
    time.sleep(2)
    v.datos["activity_restaurada"] = v.superior()
    v.datos["pila_tras_reinicio"] = v.pila()
    v.ok("F09 La tarea se restaura sin duplicar MainActivity", [c for c, _ in v.pila()].count(PRINCIPAL) == 1)
    if v.superior() != AGENDA:
        disp.pestana("Agenda")
        disp.tocar("Abrir agenda")
        v.esperar_superior(AGENDA)
    v.ok("F10 Citas visibles tras el reinicio", disp.esperar(MASCOTAS["reprogramar"]) and disp.contiene("Estado: Programada"))
    v.captura("agenda-tras-reinicio")
    v.ok("F10 Base idéntica antes de finalizar y tras reiniciar", leer_todo(disp) == base_antes)
    disp.tocar("Atendidas")
    v.ok("F10 Historial recuperado", disp.esperar(MASCOTAS["atender"]) and disp.contiene("Estado: Atendida"))
    disp.tocar("Todas")

    # --- 11 y 15. Información comercial y ausencia de mutaciones externas ---
    comercial_final, citas_finales, _ = leer_todo(disp)
    v.datos["base_final"] = comercial_final
    v.datos["citas_finales"] = citas_finales
    v.ok("F11 Información comercial idéntica a la inicial", comercial_final == comercial_inicial)
    pedido = comercial_final["pedidos"][0] if comercial_final["pedidos"] else ()
    v.ok("F11 Importes históricos exactos", pedido[2:] == ("0.19", 34000, 3200, 5852, 36652))
    reprogramada = [c for c in citas_finales if c[2] == MASCOTAS["reprogramar"]]
    v.ok("F10 Reprogramación persistida (inicio, duración, observaciones)",
         reprogramada and reprogramada[0][4:8] == (v.epoch(plan["reprogramada"][0]), 45, "PROGRAMADA", OBSERVACION))
    v.ok("F15 Tres citas en total", len(citas_finales) == 3)

    # --- Enlace recibido después de finalizar el proceso con la agenda abierta ---
    v.ok("F13 AgendaActivity abierta antes de la segunda finalización", v.superior() == AGENDA)
    pid_previo = disp.pid()
    v.datos["ordenes_am_kill_segunda_finalizacion"] = finalizar_proceso(disp)
    v.datos["pid_segunda_finalizacion"] = [pid_previo, disp.pid()]
    v.ok("F13 Proceso finalizado antes del enlace", disp.pid() == "")
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE)
    v.ok("F13 Tras finalizar el proceso, el enlace muestra el historial",
         v.esperar_superior(PRINCIPAL) and disp.esperar("Historial de pedidos") and disp.contiene("Abrir pedido PED-001"))
    componentes = pila_estable(v, lambda c: AGENDA not in c and RECEPTOR not in c)
    v.datos["enlace_tras_finalizar"] = {"salida": salida.strip(), "superior": v.superior(), "pila": v.pila(), "pid": disp.pid()}
    v.ok("F13 Tras finalizar el proceso, sin agenda ni MainActivity duplicada",
         AGENDA not in componentes and componentes.count(PRINCIPAL) == 1 and disp.pid() not in ("", pid_previo))
    v.captura("enlace-tras-finalizar-proceso")
    v.ok("F15 Sin mutaciones por el enlace tras finalizar", leer_todo(disp)[:2] == (comercial_final, citas_finales))

    # --- Logcat: los datos ficticios ingresados no se registran desde el proceso de la aplicación ---
    # La búsqueda se limita al UID del paquete. Otros dos orígenes registran estos textos y se informan por
    # separado, sin atribuirse a la aplicación: ``uiautomator dump`` registra los textos que recorre, y en
    # Android 17 ``adbd`` registra cada orden de shell recibida, incluido el texto de ``input text``.
    paquetes = disp.shell("sh", "-c", f"'pm list packages -U {PAQUETE}'").splitlines()
    uid = next((l.split("uid:", 1)[1].split(",")[0].strip() for l in paquetes if l.startswith(f"package:{PAQUETE} ")), "")
    v.datos["uid_aplicacion"] = uid
    registro_app = disp.ejecutar("logcat", "-d", f"--uid={uid}", permitir_error=True) if uid else ""
    registro = disp.ejecutar("logcat", "-d", permitir_error=True)
    sensibles = [CLIENTE, CORREO, OBSERVACION, MOTIVO] + list(MASCOTAS.values())
    apariciones = {valor: registro_app.count(valor) for valor in sensibles}
    v.datos["logcat_apariciones_proceso_aplicacion"] = apariciones
    v.datos["logcat_lineas_proceso_aplicacion"] = len(registro_app.splitlines())
    v.datos["logcat_apariciones_totales"] = {valor: registro.count(valor) for valor in sensibles}
    lineas = registro.splitlines()
    v.datos["logcat_apariciones_uiautomator"] = {
        valor: sum(valor in l for l in lineas if "AccessibilityNodeInfoDumper" in l) for valor in sensibles}
    v.datos["logcat_apariciones_ordenes_adb"] = {
        valor: sum(valor in l for l in lineas if " adbd " in l and "adbd service requested" in l) for valor in sensibles}
    externas = [l for l in lineas if any(valor in l for valor in sensibles)]
    with open(os.path.join(v.salida, "logcat-apariciones-externas.txt"), "w", encoding="utf-8", newline="\n") as archivo:
        archivo.write("\n".join(externas) + ("\n" if externas else ""))
    with open(os.path.join(v.salida, "logcat-aplicacion.txt"), "w", encoding="utf-8", newline="\n") as archivo:
        archivo.write(registro_app)
    v.ok("Logcat de la aplicación disponible", bool(uid) and v.datos["logcat_lineas_proceso_aplicacion"] > 0)
    v.ok("Logcat de la aplicación sin nombres, correos, mascotas, motivos ni observaciones", not any(apariciones.values()))
    v.ok("Toda aparición en Logcat proviene de uiautomator o de las órdenes ADB del procedimiento",
         all(v.datos["logcat_apariciones_totales"][valor] == v.datos["logcat_apariciones_uiautomator"][valor]
             + v.datos["logcat_apariciones_ordenes_adb"][valor] for valor in sensibles))

if __name__ == "__main__":
    sys.exit(main())
