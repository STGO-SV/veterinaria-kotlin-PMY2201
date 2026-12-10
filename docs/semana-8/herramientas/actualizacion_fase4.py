"""Comprobación de actualización real sobre una instalación de Fase 3 (Fase 4).

Complementa la prueba instrumentada de migración (``MigracionRoomTest``): aquí la base de la versión 1
la crea la propia aplicación de Fase 3 instalada en el dispositivo, y la migración la ejecuta la versión
nueva al iniciarse tras una actualización con ``adb install -r`` (sin desinstalar ni borrar datos).

1. Prepara un entorno controlado: borra los datos del paquete e instala el APK de referencia de Fase 3
   (commit 417324b, generado en una extracción independiente con ``git archive``).
2. Registra con la interfaz de Fase 3 un cliente ficticio seleccionado, el pedido PED-001 y un carrito
   pendiente; conserva una copia lógica de las tablas comerciales y la versión del esquema (1).
3. Actualiza con ``adb install -r`` el APK de Fase 4, firmado con la misma clave debug.
4. Inicia la aplicación y comprueba la versión 2 del esquema, la tabla ``citas`` vacía y las tablas
   comerciales idénticas; comprueba en la interfaz la selección, el carrito y el historial.
5. Abre AgendaActivity, registra una cita, finaliza el proceso y la recupera tras reiniciar.
6. Comprueba que las funciones comerciales siguen operativas confirmando un segundo pedido.

Uso:

    python actualizacion_fase4.py --adb <adb> --serial emulator-5554 --apk-anterior fase3.apk --apk-nuevo app-debug.apk --salida <dir>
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
from validacion_fase3 import CLIENTE, CORREO, PRINCIPAL, ajustes, preparar, restablecer  # noqa: E402
from validacion_fase4 import AGENDA, MOTIVO, Agenda, leer_todo  # noqa: E402

MASCOTA = "Nala"


def paquete(disp):
    texto = disp.shell("dumpsys", "package", PAQUETE)
    campos = {}
    for clave in ("versionCode", "versionName", "firstInstallTime", "lastUpdateTime"):
        coincidencia = re.search(rf"{clave}=(\S+(?: \S+)?)", texto)
        campos[clave] = coincidencia.group(1) if coincidencia else ""
    campos["firma"] = re.findall(r"signatures=\S+", texto)[:1] or re.findall(r"Signatures: \[[^\]]*\]", texto)[:1]
    return campos


def main():
    parametros = argparse.ArgumentParser()
    parametros.add_argument("--adb", default="adb")
    parametros.add_argument("--serial", required=True)
    parametros.add_argument("--apk-anterior", required=True)
    parametros.add_argument("--apk-nuevo", required=True)
    parametros.add_argument("--salida", required=True)
    opciones = parametros.parse_args()
    os.makedirs(opciones.salida, exist_ok=True)
    disp = Dispositivo(opciones.adb, opciones.serial, opciones.salida)
    v = Agenda(disp, opciones.salida)
    v.datos["inicio"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    v.datos["dispositivo"] = {
        clave: disp.shell("getprop", propiedad).strip() for clave, propiedad in {
            "modelo": "ro.product.model", "android": "ro.build.version.release", "api": "ro.build.version.sdk",
            "avd": "ro.boot.qemu.avd_name"}.items()
    }
    originales = ajustes(disp)
    v.datos["ajustes_originales"] = originales
    try:
        ejecutar(v, opciones)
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


def ejecutar(v, opciones):
    disp = v.disp
    disp.shell("settings", "put", "system", "accelerometer_rotation", "0")
    disp.shell("settings", "put", "system", "user_rotation", "0")

    # 1. Entorno controlado con la versión anterior.
    disp.shell("pm", "clear", PAQUETE, permitir_error=True)
    disp.ejecutar("install", "-r", "-d", opciones.apk_anterior)
    disp.shell("pm", "clear", PAQUETE)
    v.datos["paquete_anterior"] = paquete(disp)

    # 2. Datos comerciales registrados por la versión anterior.
    preparar(v)
    disp.pestana("Agenda")
    v.ok("Versión anterior: la sección Agenda está en desarrollo", disp.contiene("En desarrollo", parcial=True))
    v.captura("version-anterior-agenda-en-desarrollo")
    comercial_anterior, citas_anteriores, version_anterior = leer_todo(disp)
    v.datos["base_anterior"] = comercial_anterior
    v.datos["version_esquema_anterior"] = version_anterior
    v.ok("Versión anterior: esquema 1 sin tabla citas", version_anterior == 1 and citas_anteriores is None)
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    time.sleep(1)

    # 3. Actualización que preserva los datos.
    salida = disp.ejecutar("install", "-r", opciones.apk_nuevo)
    v.datos["instalacion_nueva"] = salida.strip()
    v.datos["paquete_nuevo"] = paquete(disp)
    v.ok("Actualización con install -r aceptada", "Success" in salida)
    v.ok("Misma fecha de primera instalación (actualización, no reinstalación)",
         v.datos["paquete_nuevo"]["firstInstallTime"] == v.datos["paquete_anterior"]["firstInstallTime"])

    # 4. Inicio de la versión nueva: migración y datos anteriores.
    v.am_start("-n", PRINCIPAL)
    v.ok("La versión nueva inicia", v.esperar_superior(PRINCIPAL))
    comercial, citas, version = leer_todo(disp)
    v.datos["base_tras_actualizar"] = comercial
    v.datos["version_esquema_nueva"] = version
    v.ok("Esquema migrado a la versión 2 con la tabla citas vacía", version == 2 and citas == [])
    v.ok("Tablas comerciales idénticas tras la actualización", comercial == comercial_anterior)
    disp.pestana("Clientes")
    v.ok("Selección de cliente conservada", disp.contiene(f"Seleccionado: {CLIENTE} ({CORREO})"))
    disp.pestana("Carrito")
    v.ok("Carrito pendiente conservado", disp.contiene("Unidades en el carrito: 1"))
    disp.pestana("Pedidos")
    v.ok("Historial conservado", disp.contiene("Abrir pedido PED-001"))
    v.captura("actualizada-historial")

    # 5. Agenda: registro, finalización del proceso y recuperación.
    disp.pestana("Agenda")
    v.ok("La sección Agenda ofrece abrir la agenda", disp.contiene("Abrir agenda"))
    disp.tocar("Abrir agenda")
    v.ok("Se abre AgendaActivity", v.esperar_superior(AGENDA))
    ahora = v.ahora_local().replace(second=0, microsecond=0)
    inicio = ahora + datetime.timedelta(minutes=60 + (5 - ahora.minute % 5) % 5)
    v.datos["inicio_cita"] = inicio.isoformat()
    v.ok("Cita registrada tras la actualización", v.registrar(MASCOTA, inicio, 30))
    v.captura("actualizada-agenda-con-cita")
    pid = disp.pid()
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    time.sleep(2)
    disp.shell("am", "kill", PAQUETE)
    time.sleep(2)
    v.datos["pid_antes_y_despues"] = [pid, disp.pid()]
    v.ok("Proceso finalizado", disp.pid() == "")
    v.am_start("-n", PRINCIPAL, "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER")
    v.ok("Nuevo proceso", disp.pid() not in ("", pid))
    time.sleep(2)
    if v.superior() != AGENDA:
        disp.pestana("Agenda")
        disp.tocar("Abrir agenda")
        v.esperar_superior(AGENDA)
    v.ok("Cita recuperada en la interfaz", disp.esperar(MASCOTA) and disp.contiene("Estado: Programada"))
    comercial, citas, _ = leer_todo(disp)
    v.datos["citas"] = citas
    v.ok("Cita recuperada de la base", len(citas) == 1 and citas[0][2:4] == (MASCOTA, MOTIVO)
         and citas[0][4:7] == (v.epoch(inicio), 30, "PROGRAMADA"))
    v.ok("Datos comerciales intactos tras usar la agenda", comercial == comercial_anterior)

    # 6. Funciones comerciales operativas: confirmar el carrito pendiente como PED-002.
    disp.shell("input", "keyevent", "KEYCODE_BACK")
    v.esperar_superior(PRINCIPAL)
    disp.pestana("Carrito")
    v.ok("Pedido PED-002 confirmado tras la actualización", disp.tocar_hasta("Confirmar pedido", "Pedido PED-002 confirmado."))
    comercial_final = leer_todo(disp)[0]
    v.datos["base_final"] = comercial_final
    v.ok("Dos pedidos y carrito vacío", len(comercial_final["pedidos"]) == 2 and comercial_final["carrito"] == [])
    v.ok("PED-001 sin cambios", comercial_final["pedidos"][0] == comercial_anterior["pedidos"][0])

if __name__ == "__main__":
    sys.exit(main())
