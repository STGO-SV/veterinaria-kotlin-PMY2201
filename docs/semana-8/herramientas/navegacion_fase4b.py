"""Matriz de navegación de Fase 4B (N01 a N20): tareas, Intents y recuperación tras finalizar el proceso.

Procedimiento complementario de ``validacion_fase3.py`` y ``validacion_fase4.py`` (que no se modifican).
Ejecuta sobre un emulador, con el APK debug indicado, el procedimiento documentado en
``docs/semana-8/fase-4b/validacion-fase-4b.md``. Se usa con el APK anterior a la corrección (reproducción
de la limitación L8) y con el APK corregido.

Fuentes de los Intents:

- El ícono del lanzador se pulsa en la pantalla de inicio real del emulador (``uiautomator``), de modo
  que el Intent es el que emite el lanzador del sistema. La variante ``LANZADOR`` de
  ``validacion_fase4.py`` (``am start`` con ``MAIN``/``LAUNCHER`` y los mismos flags) solo se usa en la
  comprobación N13-ADB, que compara ambas fuentes.
- La URI ``veterinariaapp://pedidos`` se emite desde el proceso ``shell`` con ``am start -a VIEW``, sin
  componente, de modo que el sistema la resuelve con el Intent Filter declarado.

Cada escenario parte de ``am force-stop``, que finaliza el proceso y sus Activities, salvo los que
continúan el anterior de forma explícita. La finalización del proceso de los escenarios N09 a N12 usa
``am kill`` (la tarea se conserva) y se comprueba que no quede proceso del paquete antes de recuperar la
tarea; entre la finalización y la recuperación no se borran datos ni se modifica la tarea.

Registra, por escenario, la pila de Activities, el identificador de la tarea, su Intent raíz, los PID y
el bloque de ``dumpsys`` correspondiente a la tarea de la aplicación. Los ajustes del sistema que modifica
se restablecen al terminar. No envía información a terceros. Uso:

    python navegacion_fase4b.py --adb <adb> --serial emulator-5554 --apk app-debug.apk --salida <directorio>
        [--repeticiones 3]
"""

import argparse
import datetime
import json
import os
import re
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from supervivencia_proceso import Dispositivo, PAQUETE  # noqa: E402
from validacion_fase3 import CLIENTE, CORREO, DETALLE, ENLACE, PRINCIPAL, ajustes, preparar, restablecer  # noqa: E402
from validacion_fase4 import (AGENDA, MOTIVO, RECEPTOR, LANZADOR, Agenda, finalizar_proceso,  # noqa: E402
                              leer_todo)

ETIQUETA_ICONO = "VeterinariaApp"
EXTRA_ID_PEDIDO = "cl.duoc.veterinariaapp.extra.ID_PEDIDO"
# Valores ficticios sin tildes (``input text`` de ADB solo admite ASCII).
MASCOTA_CITA = "Rex"
MASCOTA_BORRADOR = "Bobi"
VER = ("-a", "android.intent.action.VIEW", "-d", ENLACE)


class Navegacion(Agenda):
    """Operaciones y lecturas de estado para la matriz de navegación."""

    def __init__(self, disp, salida):
        super().__init__(disp, salida)
        self.instantaneas = []

    # --- Lectura del estado del sistema ---

    def tareas(self):
        """Bloques de ``dumpsys activity recents`` de las tareas del paquete: id, Intent raíz y texto."""
        texto = self.disp.shell("dumpsys", "activity", "recents")
        bloques, actual = [], None
        for linea in texto.splitlines():
            if re.match(r"\s*\* Recent #\d+:", linea):
                actual = [linea] if f":{PAQUETE}" in linea else None
                if actual is not None:
                    bloques.append(actual)
            elif actual is not None and linea.startswith("    "):
                actual.append(linea)
            else:
                actual = None
        resultado = []
        for bloque in bloques:
            identificador = re.search(r"#(\d+) type=", bloque[0])
            raiz = next((l.strip() for l in bloque if l.strip().startswith("intent={")), "")
            resultado.append({"id": identificador.group(1) if identificador else "", "raiz": raiz, "bloque": bloque})
        return resultado

    def bloque_actividades(self):
        """Bloque de ``dumpsys activity activities`` de las tareas del paquete (sin el resto del sistema)."""
        lineas = self.disp.shell("dumpsys", "activity", "activities").splitlines()
        salida, dentro = [], False
        for linea in lineas:
            if re.match(r"  \* Task\{", linea):
                dentro = f":{PAQUETE}" in linea
            elif dentro and not linea.startswith("   "):
                dentro = False
            if dentro:
                salida.append(linea)
        return salida

    def registros(self):
        """Activities del paquete, de la superior a la inferior.

        Cada elemento es (identificador del ActivityRecord, componente, tarea, cerrándose). Una Activity
        ya finalizada puede seguir unos segundos en dumpsys con el marcador ``f}`` (``finishing=true``,
        estado STOPPING) hasta que el sistema completa su destrucción; no forma parte de la pila de Atrás.
        """
        texto = self.disp.shell("dumpsys", "activity", "activities")
        return [(r, c, t, bool(f)) for r, c, t, f in
                re.findall(r"\* ActivityRecord\{(\S+) \S+ (cl\.duoc\.veterinariaapp/\S+) t(\d+)( f\})?", texto)]

    def pila(self, registros=None):
        """Componentes de la pila de Atrás: registros del paquete que no se están cerrando."""
        registros = self.registros() if registros is None else registros
        return [corto(c) for _, c, _, cerrandose in registros if not cerrandose]

    def instantanea(self, escenario, momento):
        """Registra pila, tareas, PID y Activity superior; guarda los bloques de dumpsys en un archivo."""
        registros = self.registros()
        tareas = self.tareas()
        estado = {
            "escenario": escenario, "momento": momento,
            "pila": self.pila(registros),
            "registros": [{"id": r, "componente": corto(c), "tarea": t, "cerrandose": f} for r, c, t, f in registros],
            "tareas": [{"id": t["id"], "raiz": t["raiz"]} for t in tareas],
            "pid": self.disp.pid(),
            "superior": self.superior(),
        }
        self.instantaneas.append(estado)
        nombre = os.path.join(self.salida, "dumpsys", f"{escenario}-{momento}.txt")
        os.makedirs(os.path.dirname(nombre), exist_ok=True)
        with open(nombre, "w", encoding="utf-8", newline="\n") as archivo:
            archivo.write("# dumpsys activity recents (tareas del paquete)\n")
            for t in tareas:
                archivo.write("\n".join(t["bloque"]) + "\n")
            archivo.write("\n# dumpsys activity activities (tareas del paquete)\n")
            archivo.write("\n".join(self.bloque_actividades()) + "\n")
        return estado

    def esperar_pila(self, condicion, segundos=10):
        limite = time.time() + segundos
        pila = self.pila()
        while not condicion(pila) and time.time() < limite:
            time.sleep(0.5)
            pila = self.pila()
        return pila

    # --- Acciones ---

    def pulsar_icono(self):
        """Pulsa el ícono de la aplicación en la pantalla de inicio del lanzador del sistema."""
        disp = self.disp
        disp.shell("input", "keyevent", "KEYCODE_HOME")
        time.sleep(2)
        self.plegar_panel()
        limites = disp.buscar(ETIQUETA_ICONO, desplazar=False, intentos=3)
        if limites is None:
            ancho, alto = disp.tamano()
            disp.shell("input", "swipe", str(ancho // 2), str(int(alto * 0.85)), str(ancho // 2), str(int(alto * 0.2)), "300")
            time.sleep(2)
            limites = disp.buscar(ETIQUETA_ICONO, desplazar=False, intentos=3)
        if limites is None:
            disp.registro.write("! ícono no encontrado\n")
            return False
        disp.registro.write(f"# toque del ícono {ETIQUETA_ICONO} en {limites}\n")
        self.tocar_limites(limites)
        time.sleep(2)
        return True

    def enviar_enlace(self, *extra):
        return self.am_start(*VER, *extra)

    def iniciar_en_frio(self, origen):
        """Finaliza el proceso y sus Activities; inicia desde el ícono o desde la URI.

        ``force-stop`` finaliza todas las Activities, pero Recientes puede conservar una entrada inactiva
        de la tarea (sin Activities) hasta que una tarea nueva la sustituye. Se exige que no queden
        Activities ni proceso y que el inicio cree una tarea con un identificador distinto.
        """
        self.disp.shell("am", "force-stop", PAQUETE)
        self.plegar_panel()
        limite = time.time() + 10
        while (self.registros() or self.disp.pid()) and time.time() < limite:
            time.sleep(0.5)
        previas = {t["id"] for t in self.tareas()}
        sin_actividades = not self.registros() and self.disp.pid() == ""
        if origen == "icono":
            self.pulsar_icono()
        else:
            self.enviar_enlace()
        listo = self.esperar_superior(PRINCIPAL, segundos=15)
        self.plegar_panel()
        nuevas = {t["id"] for t in self.tareas()}
        return sin_actividades and listo and len(nuevas) == 1 and not (nuevas & previas)

    def plegar_panel(self):
        """Pliega el panel de notificaciones del sistema, por si un gesto anterior lo desplegó."""
        self.disp.shell("cmd", "statusbar", "collapse", permitir_error=True)
        time.sleep(0.5)

    def pestana(self, nombre):
        """Cambia de sección solo con la aplicación en primer plano.

        ``Dispositivo.pestana`` desliza hacia abajo para volver al inicio de la lista; si la aplicación
        aún no está en primer plano, ese gesto actúa sobre el lanzador y despliega el panel de
        notificaciones, que intercepta los toques, el texto y Atrás.
        """
        self.plegar_panel()
        self.esperar_superior(PRINCIPAL, segundos=15)
        self.disp.pestana(nombre)
        self.plegar_panel()

    def escribir(self, etiqueta, texto):
        """Toca el campo, espera a que el teclado esté visible (máximo 5 s) y escribe el texto."""
        self.disp.tocar(etiqueta)
        limite = time.time() + 5
        while "mInputShown=true" not in self.disp.shell("dumpsys", "input_method") and time.time() < limite:
            time.sleep(0.5)
        self.disp.shell("input", "text", texto.replace(" ", "%s"))
        time.sleep(0.5)

    def abrir_agenda(self):
        self.pestana("Agenda")
        self.disp.tocar("Abrir agenda")
        return self.esperar_superior(AGENDA)

    def abrir_detalle(self):
        if not self.disp.contiene("Abrir pedido PED-001"):
            self.pestana("Pedidos")
        self.disp.tocar("Abrir pedido PED-001")
        return self.esperar_superior(DETALLE) and self.disp.esperar("Pedido PED-001")

    def escribir_borrador(self):
        self.abrir_formulario()
        self.escribir("Nombre de la mascota", MASCOTA_BORRADOR)
        self.disp.ocultar_teclado()
        return self.disp.esperar(MASCOTA_BORRADOR)

    def historial_visible(self):
        return self.esperar_superior(PRINCIPAL) and self.disp.esperar("Historial de pedidos")

    def girar(self, rotacion):
        self.disp.shell("settings", "put", "system", "user_rotation", str(rotacion))
        time.sleep(3)

    def atras(self):
        self.disp.shell("input", "keyevent", "KEYCODE_BACK")
        time.sleep(1.5)


def main():
    parametros = argparse.ArgumentParser()
    parametros.add_argument("--adb", default="adb")
    parametros.add_argument("--serial", required=True)
    parametros.add_argument("--apk", required=True)
    parametros.add_argument("--salida", required=True)
    parametros.add_argument("--repeticiones", type=int, default=3)
    opciones = parametros.parse_args()
    os.makedirs(opciones.salida, exist_ok=True)
    disp = Dispositivo(opciones.adb, opciones.serial, opciones.salida)
    v = Navegacion(disp, opciones.salida)
    v.datos["inicio"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    v.datos["dispositivo"] = {
        clave: disp.shell("getprop", propiedad).strip() for clave, propiedad in {
            "modelo": "ro.product.model", "android": "ro.build.version.release", "api": "ro.build.version.sdk",
            "avd": "ro.boot.qemu.avd_name", "huella": "ro.build.fingerprint", "zona": "persist.sys.timezone"}.items()
    }
    v.datos["lanzador"] = disp.shell("cmd", "package", "resolve-activity", "--brief", "-a", "android.intent.action.MAIN",
                                     "-c", "android.intent.category.HOME").strip().splitlines()[-1:]
    originales = ajustes(disp)
    v.datos["ajustes_originales"] = originales
    disp.ejecutar("install", "-r", opciones.apk)
    try:
        ejecutar(v, opciones.repeticiones)
    except Exception:
        # Diagnóstico: estado visible en el momento de la excepción.
        disp.captura("diagnostico-excepcion")
        raise
    finally:
        restablecer(disp, originales)
        v.datos["ajustes_finales"] = ajustes(disp)
    v.ok("Ajustes del sistema restablecidos", v.datos["ajustes_finales"] == originales)

    v.datos["fin"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    v.datos["instantaneas"] = v.instantaneas
    v.datos["comprobaciones"] = v.resultados
    with open(os.path.join(opciones.salida, "resultado.json"), "w", encoding="utf-8", newline="\n") as archivo:
        json.dump(v.datos, archivo, ensure_ascii=False, indent=2)
    fallidas = [r for r in v.resultados if r["resultado"] != "aprobada"]
    print(f"{len(v.resultados) - len(fallidas)} aprobadas, {len(fallidas)} fallidas")
    for r in fallidas:
        print("  FALLIDA:", r["comprobacion"])
    return 1 if fallidas else 0


def corto(componente):
    """Nombre de clase de un componente ``paquete/.Clase``."""
    return componente.split("/", 1)[-1].lstrip(".")


def raiz_de_lanzador(raiz):
    """El Intent raíz equivale al del ícono: MAIN, solo la categoría LAUNCHER, MainActivity y sin URI."""
    return ("act=android.intent.action.MAIN" in raiz and "cat=[android.intent.category.LAUNCHER]" in raiz
            and f"cmp={PRINCIPAL}" in raiz and " dat=" not in raiz)


def ejecutar(v, repeticiones):
    disp = v.disp
    disp.shell("settings", "put", "system", "accelerometer_rotation", "0")
    disp.shell("settings", "put", "system", "user_rotation", "0")
    disp.shell("logcat", "-c", permitir_error=True)

    # --- Preparación: datos comerciales de Fase 3 y una cita programada para el día siguiente ---
    preparar(v)
    disp.shell("am", "force-stop", PAQUETE)
    v.am_start(*LANZADOR)
    v.esperar_superior(PRINCIPAL, segundos=15)
    v.abrir_agenda()
    manana = (v.ahora_local() + datetime.timedelta(days=1)).replace(hour=10, minute=30, second=0, microsecond=0)
    v.ok("Preparación: cita ficticia registrada", v.registrar(MASCOTA_CITA, manana, 30))
    v.atras()
    base = leer_todo(disp)
    v.datos["base_inicial"] = base
    v.ok("Preparación: esquema versión 2 con una cita", base[2] == 2 and base[1] is not None and len(base[1]) == 1)

    def sin_mutaciones(escenario):
        v.ok(f"N17 {escenario}: sin mutaciones comerciales ni de agenda", leer_todo(disp) == base)

    # --- N16: apertura externa de Activities internas ---
    salida = v.am_start("-n", AGENDA)
    v.datos["N16_agenda"] = salida.strip()
    v.ok("N16 AgendaActivity no se abre desde fuera", ("Permission Denial" in salida or "not exported" in salida)
         and v.superior() != AGENDA)
    salida = v.am_start("-n", DETALLE, "--es", EXTRA_ID_PEDIDO, "PED-001")
    v.datos["N16_detalle"] = salida.strip()
    v.ok("N16 DetallePedidoActivity no se abre desde fuera", ("Permission Denial" in salida or "not exported" in salida)
         and v.superior() != DETALLE)
    paquete = disp.shell("dumpsys", "package", PAQUETE)
    v.datos["N16_dumpsys_package"] = [l.strip() for l in paquete.splitlines() if "Activity" in l and PAQUETE in l][:12]

    # --- N01: inicio ordinario desde el ícono ---
    v.ok("N01 Sin Activities ni proceso previos; el ícono crea una tarea nueva", v.iniciar_en_frio("icono"))
    e = v.instantanea("N01", "inicio")
    v.ok("N01 Una sola tarea con raíz MAIN/LAUNCHER emitida por el lanzador",
         len(e["tareas"]) == 1 and raiz_de_lanzador(e["tareas"][0]["raiz"]))
    v.ok("N01 Pila con una sola MainActivity", e["pila"] == ["MainActivity"])
    v.captura("n01-inicio-desde-icono")

    # --- N02: inicio en frío desde la URI ---
    v.ok("N02 Sin Activities ni proceso previos; la URI crea una tarea nueva", v.iniciar_en_frio("enlace"))
    v.ok("N02 Historial visible", v.historial_visible())
    pila = v.esperar_pila(lambda p: corto(RECEPTOR) not in p)
    e = v.instantanea("N02", "tras-enlace")
    v.ok("N02 Una sola tarea de la aplicación", len(e["tareas"]) == 1)
    v.ok("N02 La raíz de la tarea equivale al Intent del ícono", e["tareas"] and raiz_de_lanzador(e["tareas"][0]["raiz"]))
    v.ok("N02 Pila con una sola MainActivity y sin el receptor", pila == ["MainActivity"])
    v.captura("n02-enlace-en-frio")
    principales = [r["id"] for r in e["registros"] if r["componente"] == "MainActivity" and not r["cerrandose"]]
    registro_principal = principales[0] if principales else ""
    tarea = e["tareas"][0]["id"] if e["tareas"] else ""
    pid = e["pid"]

    def misma_instancia(estado):
        return [r["id"] for r in estado["registros"]
                if r["componente"] == "MainActivity" and not r["cerrandose"]] == [registro_principal]

    # --- N03: URI con MainActivity visible ---
    v.pestana("Clientes")
    v.enviar_enlace()
    v.ok("N03 Historial visible", v.historial_visible())
    e = v.instantanea("N03", "tras-enlace")
    v.ok("N03 Misma MainActivity, misma tarea y mismo proceso",
         misma_instancia(e) and [t["id"] for t in e["tareas"]] == [tarea] and e["pid"] == pid)

    # --- N08: recreación después de recibir la URI; el enlace no se vuelve a aplicar ---
    v.pestana("Clientes")
    v.girar(1)
    v.ok("N08 Tras la recreación sigue la sección elegida por el usuario",
         v.esperar_superior(PRINCIPAL) and disp.esperar("Registrar cliente", segundos=10)
         and not disp.contiene("Historial de pedidos"))
    v.captura("n08-recreacion-tras-enlace")
    v.girar(0)
    v.ok("N08 De vuelta en vertical, sin reaplicar el enlace", disp.esperar("Registrar cliente", segundos=10)
         and not disp.contiene("Historial de pedidos"))
    e = v.instantanea("N08", "tras-recreacion")
    v.ok("N08 Misma MainActivity tras la recreación", misma_instancia(e))

    # --- N04 y N19: URI con AgendaActivity visible y un formulario no confirmado ---
    v.ok("N04 AgendaActivity visible", v.abrir_agenda())
    v.ok("N19 Borrador escrito en el formulario", v.escribir_borrador())
    v.enviar_enlace()
    v.ok("N04 Historial visible", v.historial_visible())
    pila = v.esperar_pila(lambda p: "AgendaActivity" not in p and corto(RECEPTOR) not in p)
    e = v.instantanea("N04", "tras-enlace")
    v.ok("N04 La agenda se cierra; misma MainActivity y misma tarea",
         pila == ["MainActivity"] and misma_instancia(e) and [t["id"] for t in e["tareas"]] == [tarea])
    v.captura("n04-enlace-con-agenda")
    v.abrir_agenda()
    v.ok("N19 El enlace descarta el formulario no confirmado sin registrar la cita",
         disp.esperar(MASCOTA_CITA) and not disp.contiene(MASCOTA_BORRADOR) and not disp.contiene("Nombre de la mascota"))
    v.atras()
    sin_mutaciones("N04")

    # --- N05: URI con DetallePedidoActivity visible; selector de aplicaciones ---
    v.ok("N05 DetallePedidoActivity visible", v.abrir_detalle())
    disp.tocar(descripcion="Compartir el resumen del pedido PED-001 con otra aplicación")
    time.sleep(3)
    selector = v.superior()
    v.datos["N05_selector"] = selector
    v.ok("N05 Se abre el selector del sistema", "Chooser" in selector or "intentresolver" in selector or "ResolverActivity" in selector)
    v.captura("n05-selector-compartir")
    v.atras()
    v.ok("N05 Al cancelar el selector vuelve al detalle", v.esperar_superior(DETALLE))
    v.enviar_enlace()
    v.ok("N05 Historial visible", v.historial_visible())
    pila = v.esperar_pila(lambda p: "DetallePedidoActivity" not in p and corto(RECEPTOR) not in p)
    e = v.instantanea("N05", "tras-enlace")
    v.ok("N05 El detalle se cierra; misma MainActivity y misma tarea",
         pila == ["MainActivity"] and misma_instancia(e) and [t["id"] for t in e["tareas"]] == [tarea])
    sin_mutaciones("N05")

    # --- N06: URI con la aplicación en segundo plano ---
    v.pestana("Clientes")
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    time.sleep(2)
    v.ok("N06 Aplicación en segundo plano", not v.superior().startswith(PAQUETE))
    v.enviar_enlace()
    v.ok("N06 Historial visible al frente", v.historial_visible())
    e = v.instantanea("N06", "tras-enlace")
    v.ok("N06 Misma MainActivity, misma tarea y mismo proceso",
         misma_instancia(e) and [t["id"] for t in e["tareas"]] == [tarea] and e["pid"] == pid)

    # --- N07: URI consecutivas ---
    for _ in range(3):
        v.enviar_enlace()
    v.ok("N07 Historial visible", v.historial_visible())
    pila = v.esperar_pila(lambda p: corto(RECEPTOR) not in p)
    e = v.instantanea("N07", "tras-tres-enlaces")
    v.ok("N07 Una sola MainActivity, sin el receptor y una sola tarea",
         pila == ["MainActivity"] and misma_instancia(e) and len(e["tareas"]) == 1)

    # --- N20: extras, flags y permisos del emisor no se propagan ---
    v.pestana("Clientes")
    salida = v.enviar_enlace("--es", EXTRA_ID_PEDIDO, "PED-001", "--ez", "vaciar_carrito", "true",
                             "--grant-read-uri-permission", "--activity-clear-task", "--activity-multiple-task")
    v.datos["N20_salida"] = salida.strip()
    v.ok("N20 Se muestra el historial y no el detalle pedido en el extra",
         v.historial_visible() and v.superior() != DETALLE)
    pila = v.esperar_pila(lambda p: corto(RECEPTOR) not in p)
    e = v.instantanea("N20", "tras-enlace-con-extras")
    v.ok("N20 CLEAR_TASK y MULTIPLE_TASK no afectan a la tarea: misma MainActivity y una sola tarea",
         pila == ["MainActivity"] and misma_instancia(e) and [t["id"] for t in e["tareas"]] == [tarea])
    sin_mutaciones("N20")
    v.datos["N20_nota"] = ("ClipData no puede emitirse con am start; su descarte se comprueba en la prueba "
                           "instrumentada A34.")

    # --- N15: URI no autorizadas ---
    for uri, resuelve in (("veterinariaapp://pedidos/PED-001", True), ("veterinariaapp://pedidos?accion=cancelar&cita=1", True),
                          ("veterinariaapp://agenda", False)):
        salida = v.am_start("-a", "android.intent.action.VIEW", "-d", uri)
        v.datos.setdefault("N15", []).append({"uri": uri, "salida": salida.strip(), "superior": v.superior()})
        if resuelve:
            v.ok(f"N15 {uri}: aviso «Enlace no admitido» en MainActivity",
                 v.esperar_superior(PRINCIPAL) and disp.esperar("Enlace no admitido"))
            disp.tocar("Entendido")
        else:
            v.ok(f"N15 {uri}: el sistema no la resuelve hacia la aplicación",
                 "unable to resolve" in salida.lower() or "no activity" in salida.lower())
    salida = v.am_start("-n", PRINCIPAL, "-a", "android.intent.action.VIEW", "-d", "veterinariaapp://agenda")
    v.ok("N15 Intent explícito a MainActivity con URI no autorizada: aviso",
         v.esperar_superior(PRINCIPAL) and disp.esperar("Enlace no admitido"))
    v.captura("n15-enlace-no-admitido")
    disp.tocar("Entendido")
    e = v.instantanea("N15", "tras-rechazos")
    v.ok("N15 Una sola MainActivity tras los rechazos", e["pila"].count("MainActivity") == 1)
    sin_mutaciones("N15")

    # --- N09 a N14 y N19: finalización del proceso y recuperación desde el ícono ---
    criticos = [("N09", "icono", "agenda"), ("N10", "icono", "detalle"), ("N11", "enlace", "agenda"), ("N12", "enlace", "detalle")]
    v.datos["repeticiones"] = []
    for escenario, origen, destino in criticos:
        escenario_muerte(v, escenario, origen, destino, base, capturar=True, recrear=(escenario == "N11"))
    for numero in range(1, repeticiones + 1):
        for escenario, origen, destino in criticos[2:]:
            aprobado = escenario_muerte(v, f"{escenario}-R{numero}", origen, destino, base)
            v.datos["repeticiones"].append({"escenario": escenario, "repeticion": numero, "aprobada": aprobado})
    escenario_muerte(v, "N13-ADB", "enlace", "agenda", base, recuperar_con_adb=True)

    # --- N18: ninguna instantánea con MainActivity duplicada ---
    # Criterio estricto: se cuentan también las MainActivity que se están cerrando.
    duplicadas = [f"{e['escenario']}/{e['momento']}" for e in v.instantaneas
                  if sum(r["componente"] == "MainActivity" for r in e["registros"]) > 1]
    v.datos["N18_instantaneas_duplicadas"] = duplicadas
    v.ok(f"N18 Ninguna de las {len(v.instantaneas)} instantáneas tiene MainActivity duplicada", not duplicadas)

    logcat(v)


def escenario_muerte(v, escenario, origen, destino, base, capturar=False, recrear=False, recuperar_con_adb=False):
    """Tarea creada desde ``origen`` (ícono o URI), ``destino`` visible, ``am kill`` y recuperación.

    Devuelve si todas las comprobaciones del escenario se aprobaron.
    """
    disp = v.disp
    inicio = len(v.resultados)
    nombre = f"{escenario} ({'tarea desde el ícono' if origen == 'icono' else 'tarea desde la URI'}, {destino})"
    v.ok(f"{nombre}: inicio en frío", v.iniciar_en_frio(origen))
    if destino == "agenda":
        v.ok(f"{nombre}: AgendaActivity abierta", v.abrir_agenda())
        v.ok(f"N19 {nombre}: borrador escrito", v.escribir_borrador())
        if recrear:
            v.girar(1)
            v.ok(f"N19 {nombre}: borrador conservado tras la recreación por rotación",
                 v.esperar_superior(AGENDA) and disp.esperar(MASCOTA_BORRADOR))
            v.girar(0)
        esperado = ["AgendaActivity", "MainActivity"]
    else:
        v.ok(f"{nombre}: DetallePedidoActivity abierta", v.abrir_detalle())
        esperado = ["DetallePedidoActivity", "MainActivity"]
    antes = v.instantanea(escenario, "antes-de-finalizar")
    v.ok(f"{nombre}: pila previa {esperado}", antes["pila"] == esperado)
    if capturar:
        v.captura(f"{escenario.lower()}-antes-de-finalizar")

    ordenes = finalizar_proceso(disp)
    tras = v.instantanea(escenario, "tras-finalizar")
    sin_proceso = tras["pid"] == "" and PAQUETE not in disp.shell("ps", "-A", "-o", "NAME", permitir_error=True)
    v.ok(f"{nombre}: proceso finalizado (am kill, {ordenes} orden/es) y sin procesos del paquete", sin_proceso)
    v.ok(f"{nombre}: la tarea se conserva con el mismo identificador",
         [t["id"] for t in tras["tareas"]] == [t["id"] for t in antes["tareas"]] and len(tras["tareas"]) == 1)

    if recuperar_con_adb:
        v.am_start(*LANZADOR)
    else:
        v.ok(f"N13 {nombre}: ícono pulsado en el lanzador", v.pulsar_icono())
    componente = AGENDA if destino == "agenda" else DETALLE
    v.esperar_superior(componente, segundos=15)
    time.sleep(2)
    despues = v.instantanea(escenario, "tras-recuperar")
    v.ok(f"N13 {nombre}: nuevo proceso", despues["pid"] not in ("", antes["pid"]))
    v.ok(f"N13 {nombre}: misma tarea", [t["id"] for t in despues["tareas"]] == [t["id"] for t in antes["tareas"]])
    v.ok(f"N18 {nombre}: pila restaurada sin MainActivity duplicada",
         despues["pila"] == esperado)
    if destino == "agenda":
        v.ok(f"N19 {nombre}: formulario restaurado con el borrador tras finalizar el proceso",
             disp.esperar("Nombre de la mascota") and disp.contiene(MASCOTA_BORRADOR))
    else:
        v.ok(f"N13 {nombre}: detalle restaurado", disp.esperar("Pedido PED-001"))

    if capturar:
        v.captura(f"{escenario.lower()}-tras-recuperar")

    # N14: Atrás desde la Activity restaurada llega a la única MainActivity y luego sale de la tarea.
    # En la agenda, el primer Atrás cierra el formulario (con confirmación si hay un borrador) y
    # muestra el listado restaurado con la cita registrada.
    if destino == "agenda":
        v.atras()
        if disp.contiene("Descartar"):
            disp.tocar("Descartar")
            time.sleep(1)
        v.ok(f"N13 {nombre}: listado de la agenda restaurado con su cita",
             v.superior() == AGENDA and disp.esperar(MASCOTA_CITA) and not disp.contiene("Nombre de la mascota"))
    for _ in range(3):
        if v.superior() == PRINCIPAL:
            break
        v.atras()
    v.ok(f"N14 {nombre}: Atrás vuelve a MainActivity", v.esperar_superior(PRINCIPAL))
    # La Activity cerrada puede figurar unos instantes como «finishing» en dumpsys.
    v.esperar_pila(lambda p: p == ["MainActivity"])
    e = v.instantanea(escenario, "tras-atras")
    v.ok(f"N14 {nombre}: una sola MainActivity tras volver", e["pila"] == ["MainActivity"])
    v.ok(f"N14 {nombre}: MainActivity con contenido", disp.contiene("Clientes") or disp.contiene("Historial de pedidos"))
    v.atras()
    v.ok(f"N14 {nombre}: un segundo Atrás sale de la aplicación", not v.superior().startswith(PAQUETE))
    v.ok(f"N17 {nombre}: sin mutaciones comerciales ni de agenda", leer_todo(disp) == base)
    return all(r["resultado"] == "aprobada" for r in v.resultados[inicio:])


def logcat(v):
    """Los datos ficticios no se registran desde el proceso de la aplicación (criterio de Fase 4)."""
    disp = v.disp
    paquetes = disp.shell("sh", "-c", f"'pm list packages -U {PAQUETE}'").splitlines()
    uid = next((l.split("uid:", 1)[1].split(",")[0].strip() for l in paquetes if l.startswith(f"package:{PAQUETE} ")), "")
    v.datos["uid_aplicacion"] = uid
    registro_app = disp.ejecutar("logcat", "-d", f"--uid={uid}", permitir_error=True) if uid else ""
    registro = disp.ejecutar("logcat", "-d", permitir_error=True)
    sensibles = [CLIENTE, CORREO, MOTIVO, MASCOTA_CITA, MASCOTA_BORRADOR]
    apariciones = {valor: registro_app.count(valor) for valor in sensibles}
    lineas = registro.splitlines()
    v.datos["logcat_lineas_proceso_aplicacion"] = len(registro_app.splitlines())
    v.datos["logcat_apariciones_proceso_aplicacion"] = apariciones
    v.datos["logcat_apariciones_totales"] = {valor: sum(valor in l for l in lineas) for valor in sensibles}
    v.datos["logcat_apariciones_uiautomator"] = {
        valor: sum(valor in l for l in lineas if "AccessibilityNodeInfoDumper" in l) for valor in sensibles}
    v.datos["logcat_apariciones_ordenes_adb"] = {
        valor: sum(valor in l for l in lineas if " adbd " in l and "adbd service requested" in l) for valor in sensibles}
    with open(os.path.join(v.salida, "logcat-aplicacion.txt"), "w", encoding="utf-8", newline="\n") as archivo:
        archivo.write(registro_app)
    with open(os.path.join(v.salida, "logcat-apariciones-externas.txt"), "w", encoding="utf-8", newline="\n") as archivo:
        externas = [l for l in lineas if any(valor in l for valor in sensibles)]
        archivo.write("\n".join(externas) + ("\n" if externas else ""))
    v.ok("Logcat de la aplicación disponible", bool(uid) and v.datos["logcat_lineas_proceso_aplicacion"] > 0)
    v.ok("Logcat de la aplicación sin nombres, correos, motivos ni mascotas", not any(apariciones.values()))
    v.ok("Toda aparición en Logcat proviene de uiautomator o de las órdenes ADB del procedimiento",
         all(v.datos["logcat_apariciones_totales"][valor] == v.datos["logcat_apariciones_uiautomator"][valor]
             + v.datos["logcat_apariciones_ordenes_adb"][valor] for valor in sensibles))


if __name__ == "__main__":
    sys.exit(main())
