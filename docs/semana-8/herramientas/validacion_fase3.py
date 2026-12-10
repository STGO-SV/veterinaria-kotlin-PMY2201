"""Comprobación externa de Activities, Intents y ciclo de vida (Fase 3).

Ejecuta sobre un emulador, con la configuración productiva (APK debug sin latencia de demostración y
base ``veterinaria.db``), el procedimiento documentado en
``docs/semana-8/fase-3/validacion-fase-3.md``. Todas las solicitudes externas se emiten desde el
proceso ``shell`` de ADB, fuera del proceso de la aplicación:

1. Instala el APK, borra los datos (entorno controlado), registra y selecciona un cliente ficticio,
   confirma un pedido y deja un artículo en el carrito.
2. Resuelve el Intent Filter con ``cmd package query-activities`` y abre ``veterinariaapp://pedidos``
   con la aplicación cerrada y abierta.
3. Envía URI no autorizadas e intenta abrir directamente ``DetallePedidoActivity``.
4. Abre el detalle desde el historial, abre el selector real de compartir y lo cancela.
5. Recrea el detalle mediante cambios de configuración (rotación, tema oscuro, tamaño de fuente).
6. Regresa al historial, vuelve a abrir el detalle, finaliza el proceso con ``am kill`` y lo reinicia.
7. Recupera el pedido y comprueba que ninguna solicitud externa modificó los datos comerciales.

Los ajustes del sistema que modifica (rotación, modo nocturno, escala de fuente) se leen al comenzar y
se restablecen al terminar, incluso ante errores. No borra datos entre la finalización y el reinicio.
No envía información a terceros: el selector se cierra sin elegir ninguna aplicación. Uso:

    python validacion_fase3.py --adb <adb> --serial emulator-5554 --apk app-debug.apk --salida <directorio>
"""

import argparse
import datetime
import json
import os
import re
import shlex
import subprocess
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from supervivencia_proceso import Dispositivo, PAQUETE, leer_base, verificar  # noqa: E402

PRINCIPAL = f"{PAQUETE}/.MainActivity"
DETALLE = f"{PAQUETE}/.DetallePedidoActivity"
EXTRA = "cl.duoc.veterinariaapp.extra.ID_PEDIDO"
ENLACE = "veterinariaapp://pedidos"
CLIENTE = "Cliente Ficticio Fase3"
CORREO = "cliente.fase3@example.cl"
ALIMENTO = "Alimento gato senior"
PELOTA = "Pelota con cascabel para perros"
TOTAL = "Total: $36.652 CLP"


class Validacion:
    def __init__(self, disp, salida):
        self.disp, self.salida = disp, salida
        self.resultados = []
        self.datos = {}
        self.numero = 0

    def ok(self, nombre, condicion):
        verificar(self.resultados, nombre, bool(condicion))

    def captura(self, nombre):
        self.numero += 1
        self.disp.captura(f"{self.numero:02d}-{nombre}")

    def am_start(self, *argumentos):
        """`am start -W` con cada argumento entrecomillado para el shell del dispositivo.

        Registra la salida estándar y la de errores, porque los rechazos de seguridad se informan en esta.
        """
        remoto = " ".join(shlex.quote(a) for a in ("am", "start", "-W", *argumentos))
        comando = [self.disp.adb, "-s", self.disp.serial, "shell", remoto]
        resultado = subprocess.run(comando, capture_output=True)
        salida = (resultado.stdout + resultado.stderr).decode("utf-8", "replace").replace("\r\n", "\n")
        self.disp.registro.write(f"$ adb -s {self.disp.serial} shell {remoto}\n  rc={resultado.returncode} {salida.strip()}\n")
        self.disp.registro.flush()
        time.sleep(2)
        return salida

    def superior(self):
        """Componente de la Activity reanudada en primer plano."""
        texto = self.disp.shell("dumpsys", "activity", "activities")
        coincidencia = re.search(r"topResumedActivity=ActivityRecord\{\S+ \S+ (\S+)", texto) or \
            re.search(r"mResumedActivity: ActivityRecord\{\S+ \S+ (\S+)", texto)
        return coincidencia.group(1) if coincidencia else ""

    def pila(self):
        """Activities de la aplicación en sus tareas, de la superior a la inferior."""
        texto = self.disp.shell("dumpsys", "activity", "activities")
        return re.findall(r"\* ActivityRecord\{\S+ \S+ (cl\.duoc\.veterinariaapp/\S+) t(\d+)", texto)

    def esperar_superior(self, componente, segundos=10):
        limite = time.time() + segundos
        while time.time() < limite:
            if self.superior() == componente:
                return True
            time.sleep(0.5)
        return False


def ajustes(disp):
    return {
        "accelerometer_rotation": disp.shell("settings", "get", "system", "accelerometer_rotation").strip(),
        "user_rotation": disp.shell("settings", "get", "system", "user_rotation").strip(),
        "font_scale": disp.shell("settings", "get", "system", "font_scale").strip(),
        "night": disp.shell("cmd", "uimode", "night").strip(),
    }


def restablecer(disp, originales):
    for clave in ("accelerometer_rotation", "user_rotation", "font_scale"):
        valor = originales[clave]
        if valor in ("null", ""):
            disp.shell("settings", "delete", "system", clave, permitir_error=True)
        else:
            disp.shell("settings", "put", "system", clave, valor, permitir_error=True)
    modo = "yes" if "yes" in originales["night"] else "auto" if "auto" in originales["night"] else "no"
    disp.shell("cmd", "uimode", "night", modo, permitir_error=True)


def preparar(v):
    disp = v.disp
    disp.shell("pm", "clear", PAQUETE)
    disp.shell("cmd", "statusbar", "collapse", permitir_error=True)
    disp.shell("input", "keyevent", "KEYCODE_WAKEUP")
    v.am_start("-n", PRINCIPAL)
    v.ok("Interfaz inicial visible", disp.esperar("Clientes", segundos=15))
    disp.pestana("Clientes")
    disp.escribir("Nombre", CLIENTE)
    disp.escribir("Correo electrónico", CORREO)
    disp.ocultar_teclado()
    disp.tocar("Guardar cliente")
    disp.esperar("Aceptar")
    disp.tocar("Aceptar")
    disp.esperar_ausencia("Aceptar")
    time.sleep(1.5)
    v.ok("Cliente ficticio seleccionado", disp.tocar_hasta(CLIENTE, f"Seleccionado: {CLIENTE} ({CORREO})"))
    disp.pestana("Productos")
    for _ in range(4):
        disp.tocar(descripcion=f"Agregar {ALIMENTO} al carrito")
        disp.esperar(f"Se agregó {ALIMENTO} al carrito.")
    disp.tocar(descripcion=f"Agregar {PELOTA} al carrito")
    disp.pestana("Carrito")
    v.ok("Pedido PED-001 confirmado", disp.tocar_hasta("Confirmar pedido", "Pedido PED-001 confirmado."))
    disp.pestana("Productos")
    disp.tocar(descripcion=f"Agregar {PELOTA} al carrito")
    disp.esperar(f"Se agregó {PELOTA} al carrito.")
    disp.pestana("Carrito")
    v.ok("Carrito pendiente con un artículo", disp.contiene("Unidades en el carrito: 1"))
    disp.pestana("Clientes")


def verificar_detalle(v, prefijo):
    disp = v.disp
    v.ok(f"{prefijo}: identificación del pedido", disp.esperar("Pedido PED-001", segundos=10))
    v.ok(f"{prefijo}: línea con descuento por cantidad", disp.contiene("Cantidad: 4 × $8.000 CLP"))
    v.ok(f"{prefijo}: total histórico", disp.contiene(TOTAL))


def main():
    parametros = argparse.ArgumentParser()
    parametros.add_argument("--adb", default="adb")
    parametros.add_argument("--serial", required=True)
    parametros.add_argument("--apk", required=True)
    parametros.add_argument("--salida", required=True)
    opciones = parametros.parse_args()
    os.makedirs(opciones.salida, exist_ok=True)
    disp = Dispositivo(opciones.adb, opciones.serial, opciones.salida)
    v = Validacion(disp, opciones.salida)
    v.datos["inicio"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    v.datos["dispositivo"] = {
        clave: disp.shell("getprop", propiedad).strip() for clave, propiedad in {
            "modelo": "ro.product.model", "android": "ro.build.version.release",
            "api": "ro.build.version.sdk", "avd": "ro.boot.qemu.avd_name", "huella": "ro.build.fingerprint"}.items()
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


def ejecutar(v):
    disp = v.disp
    # Fijar la orientación vertical para partir de un estado conocido.
    disp.shell("settings", "put", "system", "accelerometer_rotation", "0")
    disp.shell("settings", "put", "system", "user_rotation", "0")
    preparar(v)
    base_inicial = leer_base(disp)
    v.datos["base_inicial"] = base_inicial
    v.ok("Un pedido y un carrito pendiente en la base", len(base_inicial["pedidos"]) == 1 and len(base_inicial["carrito"]) == 1)

    # --- Resolución del Intent Filter desde fuera de la aplicación (E01) ---
    consulta = disp.shell("cmd", "package", "query-activities", "--brief", "-a", "android.intent.action.VIEW",
                          "-c", "android.intent.category.BROWSABLE", "-d", ENLACE, permitir_error=True)
    otra = disp.shell("cmd", "package", "query-activities", "--brief", "-a", "android.intent.action.VIEW",
                      "-c", "android.intent.category.BROWSABLE", "-d", "veterinariaapp://clientes", permitir_error=True)
    v.datos["resolucion_enlace"] = consulta.strip()
    v.datos["resolucion_no_autorizada"] = otra.strip()
    v.ok("E01 La URI autorizada se resuelve a MainActivity", PRINCIPAL in consulta)
    v.ok("E01 Un host no autorizado no se resuelve a la aplicación", PAQUETE not in otra)

    # --- Apertura con la aplicación cerrada (E02) ---
    disp.shell("am", "force-stop", PAQUETE)
    time.sleep(1)
    v.ok("E02 Aplicación cerrada antes del enlace", disp.pid() == "")
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE)
    v.datos["enlace_cerrada"] = salida.strip()
    v.ok("E02 El enlace inicia MainActivity", "Status: ok" in salida and v.esperar_superior(PRINCIPAL))
    v.ok("E02 Se muestra el historial", disp.esperar("Historial de pedidos") and disp.contiene("Abrir pedido PED-001"))
    v.captura("enlace-aplicacion-cerrada")

    # --- Apertura con la aplicación abierta en otra sección (E03) ---
    disp.pestana("Clientes")
    v.ok("E03 Aplicación abierta en Clientes", disp.contiene(f"Seleccionado: {CLIENTE} ({CORREO})"))
    pid_abierta = disp.pid()
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE)
    v.datos["enlace_abierta"] = salida.strip()
    v.datos["pila_tras_enlace_abierta"] = v.pila()
    v.ok("E03 El enlace con la aplicación abierta muestra el historial",
         v.esperar_superior(PRINCIPAL) and disp.esperar("Historial de pedidos") and disp.contiene("Abrir pedido PED-001"))
    v.ok("E03 Mismo proceso", disp.pid() == pid_abierta)
    v.ok("E03 Una sola instancia de MainActivity (singleTop)", [c for c, _ in v.pila()].count(PRINCIPAL) == 1)
    v.captura("enlace-aplicacion-abierta")

    # --- Solicitudes externas no autorizadas (E04) ---
    for numero, uri in enumerate(["veterinariaapp://pedidos/PED-001", "veterinariaapp://pedidos?accion=confirmar&cliente=1",
                                   "veterinariaapp://pedidos:8080"], start=1):
        salida = v.am_start("-a", "android.intent.action.VIEW", "-d", uri, "--es", EXTRA, "PED-001",
                            "--es", "accion", "vaciar_carrito")
        v.datos[f"enlace_rechazado_{numero}"] = salida.strip()
        v.ok(f"E04 «{uri}» se rechaza con un aviso", disp.esperar("Enlace no admitido"))
        if numero == 1:
            v.captura("enlace-no-admitido")
        disp.tocar("Entendido")
        v.ok(f"E04 «{uri}» no abre el detalle", v.superior() == PRINCIPAL)
        v.ok(f"E04 «{uri}» no duplica MainActivity", [c for c, _ in v.pila()].count(PRINCIPAL) == 1)
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", "veterinariaapp://clientes")
    v.datos["enlace_sin_resolver"] = salida.strip()
    v.ok("E04 Un host no autorizado no llega a la aplicación", "Error" in salida or "unable to resolve" in salida.lower())

    # --- Apertura directa del detalle no exportado (E05) ---
    salida = v.am_start("-n", DETALLE, "--es", EXTRA, "PED-001")
    v.datos["detalle_directo"] = salida.strip()
    v.ok("E05 DetallePedidoActivity rechaza la apertura externa",
         ("Permission Denial" in salida or "not exported" in salida) and v.superior() != DETALLE)
    paquete = disp.shell("dumpsys", "package", PAQUETE)
    v.datos["dumpsys_package_extracto"] = [l.strip() for l in paquete.splitlines() if "Activity" in l and PAQUETE in l][:10]

    v.ok("E06 Sin mutaciones tras las solicitudes externas", leer_base(disp) == base_inicial)

    # --- Navegación explícita al detalle (E07) ---
    v.ok("E07 MainActivity en primer plano", v.superior() == PRINCIPAL)
    disp.pestana("Pedidos")
    v.captura("historial-accion-abrir")
    disp.tocar("Abrir pedido PED-001")
    v.ok("E07 Se abre DetallePedidoActivity", v.esperar_superior(DETALLE))
    v.datos["pila_con_detalle"] = v.pila()
    verificar_detalle(v, "E07")
    v.captura("detalle-encabezado")
    disp.desplazar()
    disp.desplazar()
    v.captura("detalle-desglose")
    for _ in range(3):
        disp.desplazar(abajo=False)

    # --- Selector real de compartir (E08) ---
    disp.tocar(descripcion="Compartir el resumen del pedido PED-001 con otra aplicación")
    time.sleep(3)
    selector = v.superior()
    v.datos["selector"] = selector
    v.ok("E08 Se abre el selector del sistema", "Chooser" in selector or "intentresolver" in selector or "ResolverActivity" in selector)
    textos = disp.textos()
    v.datos["selector_textos"] = [t for t in textos if t][:40]
    v.datos["selector_muestra_contenido"] = any("PED-001" in t for t in textos)
    v.captura("selector-compartir")
    disp.shell("input", "keyevent", "KEYCODE_BACK")
    time.sleep(2)
    v.ok("E08 Al cancelar vuelve a DetallePedidoActivity", v.esperar_superior(DETALLE))
    v.ok("E08 Sin mutaciones tras compartir", leer_base(disp) == base_inicial)

    # --- Recreación por cambios de configuración (E09) ---
    pid = disp.pid()
    disp.shell("settings", "put", "system", "user_rotation", "1")
    time.sleep(3)
    v.ok("E09 Rotación: el detalle se conserva", v.superior() == DETALLE and disp.esperar("Pedido PED-001"))
    v.captura("detalle-horizontal")
    disp.shell("settings", "put", "system", "user_rotation", "0")
    time.sleep(3)
    disp.shell("cmd", "uimode", "night", "yes")
    time.sleep(3)
    v.ok("E09 Tema oscuro: el detalle se conserva", v.superior() == DETALLE and disp.esperar("Pedido PED-001"))
    v.captura("detalle-tema-oscuro")
    disp.shell("cmd", "uimode", "night", "no")
    time.sleep(3)
    v.captura("detalle-tema-claro")
    disp.shell("settings", "put", "system", "font_scale", "1.5")
    time.sleep(3)
    v.ok("E09 Fuente ampliada: el detalle se conserva", v.superior() == DETALLE and disp.esperar("Pedido PED-001"))
    v.captura("detalle-fuente-ampliada")
    disp.shell("settings", "put", "system", "font_scale", v.datos["ajustes_originales"]["font_scale"]
               if v.datos["ajustes_originales"]["font_scale"] not in ("null", "") else "1.0")
    time.sleep(3)
    v.ok("E09 Recreaciones sin reiniciar el proceso", disp.pid() == pid)
    verificar_detalle(v, "E09 Tras las recreaciones")

    # --- Regreso a MainActivity con el estado conservado (E10) ---
    disp.tocar(descripcion="Volver")
    v.ok("E10 El botón superior vuelve a MainActivity", v.esperar_superior(PRINCIPAL))
    v.ok("E10 Se conserva la sección Pedidos", disp.contiene("Abrir pedido PED-001"))
    disp.pestana("Clientes")
    v.ok("E10 Se conserva la selección", disp.contiene(f"Seleccionado: {CLIENTE} ({CORREO})"))
    disp.pestana("Carrito")
    v.ok("E10 Se conserva el carrito", disp.contiene("Unidades en el carrito: 1"))
    disp.pestana("Pedidos")
    disp.tocar("Abrir pedido PED-001")
    v.ok("E10 El detalle se vuelve a abrir", v.esperar_superior(DETALLE))
    disp.shell("input", "keyevent", "KEYCODE_BACK")
    v.ok("E10 El retroceso del sistema vuelve a MainActivity", v.esperar_superior(PRINCIPAL))
    disp.tocar("Abrir pedido PED-001")
    v.ok("E10 Detalle abierto antes de finalizar el proceso", v.esperar_superior(DETALLE))
    base_antes = leer_base(disp)

    # --- Finalización efectiva del proceso (E11) ---
    pid_inicial = disp.pid()
    v.datos["pid_antes_de_finalizar"] = pid_inicial
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    time.sleep(2)
    disp.shell("am", "kill", PAQUETE)
    time.sleep(2)
    v.datos["pid_tras_finalizar"] = disp.pid()
    v.ok("E11 Proceso finalizado con am kill", disp.pid() == "")
    v.ok("E11 Ningún proceso del paquete", disp.shell("ps", "-A", "-o", "PID,NAME", permitir_error=True).count(PAQUETE) == 0)
    salida = v.am_start("-n", PRINCIPAL, "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER")
    v.datos["reinicio"] = salida.strip()
    pid_final = disp.pid()
    v.datos["pid_tras_reinicio"] = pid_final
    v.ok("E11 Nueva instancia del proceso", pid_final != "" and pid_final != pid_inicial)
    restaurada = v.superior()
    v.datos["activity_restaurada"] = restaurada
    if restaurada == DETALLE:
        verificar_detalle(v, "E11 Detalle restaurado por el sistema")
        disp.shell("input", "keyevent", "KEYCODE_BACK")
        v.esperar_superior(PRINCIPAL)
    disp.pestana("Pedidos")
    disp.tocar("Abrir pedido PED-001")
    v.ok("E11 Se abre el mismo pedido tras el reinicio", v.esperar_superior(DETALLE))
    verificar_detalle(v, "E11 Tras el reinicio")
    v.captura("detalle-tras-reinicio")
    disp.shell("input", "keyevent", "KEYCODE_BACK")
    v.esperar_superior(PRINCIPAL)
    disp.pestana("Clientes")
    v.ok("E11 Selección recuperada", disp.contiene(f"Seleccionado: {CLIENTE} ({CORREO})"))

    # --- Historial mediante el enlace tras el reinicio y ausencia de mutaciones (E12) ---
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE)
    v.ok("E12 El enlace abre el historial tras el reinicio", disp.esperar("Historial de pedidos") and disp.contiene("Abrir pedido PED-001"))
    base_final = leer_base(disp)
    v.datos["base_final"] = base_final
    v.ok("E12 Base idéntica antes de finalizar y al terminar", base_final == base_antes)
    v.ok("E12 Base idéntica a la inicial (sin mutaciones comerciales)", base_final == base_inicial)
    pedido = base_final["pedidos"][0] if base_final["pedidos"] else ()
    v.ok("E12 Importes históricos exactos", pedido[2:] == ("0.19", 34000, 3200, 5852, 36652))

    # --- Observación: enlace con DetallePedidoActivity en la cima de la tarea (sin criterio de aprobación) ---
    disp.tocar("Abrir pedido PED-001")
    v.esperar_superior(DETALLE)
    v.datos["raiz_de_la_tarea"] = v.pila()[-1:] if v.pila() else []
    salida = v.am_start("-a", "android.intent.action.VIEW", "-d", ENLACE)
    v.datos["observacion_enlace_con_detalle"] = {
        "salida": salida.strip(),
        "superior": v.superior(),
        "historial_visible": disp.buscar(texto="Historial de pedidos", desplazar=False) is not None,
        "pila": v.pila(),
    }
    v.captura("enlace-con-detalle-en-la-cima")
    v.ok("E12 Sin mutaciones tras la observación final", leer_base(disp) == base_inicial)


if __name__ == "__main__":
    sys.exit(main())
