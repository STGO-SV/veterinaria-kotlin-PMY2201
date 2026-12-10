"""Comprobación de extremo a extremo de la supervivencia a la finalización del proceso (Fase 2).

Ejecuta sobre un emulador, con la configuración productiva de la aplicación (APK debug sin
latencia de demostración y base de datos ``veterinaria.db``), el procedimiento documentado en
``docs/semana-8/fase-2/validacion-fase-2.md``:

1. Instala el APK, borra los datos de la aplicación (entorno controlado) y la inicia.
2. Registra y selecciona un cliente ficticio, confirma una compra y deja un artículo en el carrito.
3. Envía la aplicación a segundo plano y finaliza su proceso con ``am kill``.
4. Comprueba que el proceso terminó, vuelve a iniciar la aplicación y comprueba que el PID cambió.
5. Verifica en la interfaz y en una copia de la base de datos los datos recuperados.

No borra los datos de la aplicación entre la finalización y el reinicio. Requiere Python 3 y
``adb``. Uso:

    python supervivencia_proceso.py --serial emulator-5554 --apk app-debug.apk --salida <directorio>

La base de datos se copia a un directorio temporal solo para consultarla y la copia se elimina
al terminar; no forma parte de las evidencias.
"""

import argparse
import datetime
import json
import os
import re
import sqlite3
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET

PAQUETE = "cl.duoc.veterinariaapp"
ACTIVIDAD = f"{PAQUETE}/.MainActivity"
CLIENTE = "Cliente Ficticio Fase2"
CORREO = "cliente.ficticio@example.cl"
COMPRADO = "Antiparasitario (gatos y perros)"
PENDIENTE = "Pelota con cascabel para perros"


class Dispositivo:
    def __init__(self, adb, serial, salida):
        self.adb, self.serial, self.salida = adb, serial, salida
        self.registro = open(os.path.join(salida, "comandos.txt"), "a", encoding="utf-8", newline="\n")

    def ejecutar(self, *argumentos, binario=False, permitir_error=False):
        comando = [self.adb, "-s", self.serial, *argumentos]
        resultado = subprocess.run(comando, capture_output=True)
        salida = resultado.stdout if binario else resultado.stdout.decode("utf-8", "replace").replace("\r\n", "\n")
        resumen = "<binario>" if binario else salida.strip()[:300]
        self.registro.write(f"$ adb -s {self.serial} {' '.join(argumentos)}\n  rc={resultado.returncode} {resumen}\n")
        self.registro.flush()
        if resultado.returncode != 0 and not permitir_error:
            raise RuntimeError(f"Falló {' '.join(argumentos)}: {resultado.stderr.decode('utf-8', 'replace')}")
        return salida

    def shell(self, *argumentos, **opciones):
        return self.ejecutar("shell", *argumentos, **opciones)

    def pid(self):
        return self.shell("pidof", PAQUETE, permitir_error=True).strip()

    def jerarquia(self):
        self.shell("uiautomator", "dump", "/sdcard/jerarquia-fase2.xml")
        return self.ejecutar("exec-out", "cat", "/sdcard/jerarquia-fase2.xml")

    def nodos(self):
        raiz = ET.fromstring(self.jerarquia())
        for nodo in raiz.iter("node"):
            limites = [int(v) for v in re.findall(r"\d+", nodo.get("bounds", "[0,0][0,0]"))]
            yield nodo.get("text", ""), nodo.get("content-desc", ""), limites

    def buscar(self, texto=None, descripcion=None, parcial=False, desplazar=True, intentos=8, ultimo=False,
               clase=None):
        for intento in range(intentos):
            coincidencias = []
            raiz = ET.fromstring(self.jerarquia())
            for nodo in raiz.iter("node"):
                limites = [int(v) for v in re.findall(r"\d+", nodo.get("bounds", "[0,0][0,0]"))]
                objetivo = nodo.get("content-desc", "") if descripcion else nodo.get("text", "")
                buscado = descripcion or texto
                if (buscado in objetivo) if parcial else (objetivo == buscado):
                    if limites[3] > limites[1] and (clase is None or nodo.get("class") != clase):
                        coincidencias.append(limites)
            if coincidencias:
                return max(coincidencias, key=lambda l: l[1]) if ultimo else coincidencias[0]
            if not desplazar:
                break
            self.desplazar(abajo=intento < intentos // 2)
        return None

    def tocar(self, texto=None, descripcion=None, parcial=False, excluir_campos=False):
        self.ocultar_teclado()
        limites = self.buscar(texto, descripcion, parcial, clase="android.widget.EditText" if excluir_campos else None)
        if limites is None:
            raise RuntimeError(f"No se encontró {texto or descripcion!r}")
        x1, y1, x2, y2 = limites
        self.shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
        time.sleep(1.0)

    def desplazar(self, abajo=True):
        self.ocultar_teclado()
        ancho, alto = self.tamano()
        y1, y2 = (int(alto * 0.75), int(alto * 0.35)) if abajo else (int(alto * 0.35), int(alto * 0.75))
        self.shell("input", "swipe", str(ancho // 2), str(y1), str(ancho // 2), str(y2), "300")
        time.sleep(0.8)

    def tamano(self):
        medida = re.search(r"(\d+)x(\d+)", self.shell("wm", "size").splitlines()[-1])
        return int(medida.group(1)), int(medida.group(2))

    def pestana(self, nombre):
        candidatos = [(l[1], l) for t, d, l in self.nodos() if t == nombre]
        if not candidatos:
            self.desplazar(abajo=False)
            candidatos = [(l[1], l) for t, d, l in self.nodos() if t == nombre]
        _, (x1, y1, x2, y2) = min(candidatos)
        self.shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
        time.sleep(1.2)
        for _ in range(4):
            self.desplazar(abajo=False)

    def escribir(self, etiqueta, texto):
        self.tocar(etiqueta)
        self.shell("input", "text", texto.replace(" ", "%s"))
        time.sleep(0.5)

    def ocultar_teclado(self):
        if "mInputShown=true" in self.shell("dumpsys", "input_method"):
            self.shell("input", "keyevent", "KEYCODE_BACK")
            time.sleep(0.8)

    def captura(self, nombre):
        with open(os.path.join(self.salida, nombre + ".png"), "wb") as archivo:
            archivo.write(self.ejecutar("exec-out", "screencap", "-p", binario=True))
        with open(os.path.join(self.salida, nombre + ".xml"), "w", encoding="utf-8", newline="\n") as archivo:
            archivo.write(self.jerarquia())

    def textos(self):
        return [t for t, _, _ in self.nodos() if t] + [d for _, d, _ in self.nodos() if d]

    def contiene(self, texto, parcial=False):
        return self.buscar(texto=texto, parcial=parcial) is not None

    def esperar(self, texto, segundos=10, parcial=False):
        """Espera a que el texto aparezca sin desplazar la pantalla."""
        limite = time.time() + segundos
        while time.time() < limite:
            if self.buscar(texto=texto, parcial=parcial, desplazar=False) is not None:
                return True
            time.sleep(0.5)
        return False

    def esperar_ausencia(self, texto, segundos=10):
        limite = time.time() + segundos
        while time.time() < limite:
            if self.buscar(texto=texto, desplazar=False) is None:
                return True
            time.sleep(0.5)
        return False

    def tocar_hasta(self, objetivo, esperado, intentos=3):
        """Toca un elemento, excluidos los campos de texto, hasta observar el texto esperado."""
        for _ in range(intentos):
            self.tocar(objetivo, excluir_campos=True)
            if self.esperar(esperado, segundos=5) or self.contiene(esperado):
                return True
        return False


def copiar_base(dispositivo, destino):
    for sufijo in ("", "-wal", "-shm"):
        datos = dispositivo.ejecutar("exec-out", "run-as", PAQUETE, "cat", f"databases/veterinaria.db{sufijo}",
                                     binario=True, permitir_error=True)
        if datos and not datos.startswith(b"cat:"):
            with open(os.path.join(destino, "veterinaria.db" + sufijo), "wb") as archivo:
                archivo.write(datos)
    conexion = sqlite3.connect(os.path.join(destino, "veterinaria.db"))
    try:
        consulta = lambda sql: conexion.execute(sql).fetchall()
        return {
            "productos": consulta("SELECT nombre, precio_neto, existencias FROM productos ORDER BY id"),
            "clientes": consulta("SELECT id, nombre, correo FROM clientes ORDER BY id"),
            "pedidos": consulta("SELECT numero, cliente_id, tasa_iva, subtotal, descuento, impuesto, total FROM pedidos"),
            "lineas_pedido": consulta("SELECT pedido_id, nombre_producto, precio_unitario, cantidad, subtotal FROM lineas_pedido"),
            "carrito": consulta("SELECT p.nombre, c.cantidad FROM carrito c JOIN productos p ON p.id = c.producto_id ORDER BY c.orden"),
            "sesion": consulta("SELECT id, cliente_seleccionado_id FROM sesion"),
        }
    finally:
        conexion.close()


def leer_base(dispositivo):
    """Copia la base a un directorio temporal, la consulta y elimina la copia."""
    with tempfile.TemporaryDirectory(prefix="fase2-base-") as destino:
        return copiar_base(dispositivo, destino)


def verificar(resultados, nombre, condicion):
    resultados.append({"comprobacion": nombre, "resultado": "aprobada" if condicion else "fallida"})
    print(("OK   " if condicion else "FALLO"), nombre)


def main():
    parametros = argparse.ArgumentParser()
    parametros.add_argument("--adb", default="adb")
    parametros.add_argument("--serial", required=True)
    parametros.add_argument("--apk", required=True)
    parametros.add_argument("--salida", required=True)
    opciones = parametros.parse_args()
    os.makedirs(opciones.salida, exist_ok=True)
    disp = Dispositivo(opciones.adb, opciones.serial, opciones.salida)
    resultados, datos = [], {"inicio": datetime.datetime.now().astimezone().isoformat(timespec="seconds")}
    datos["dispositivo"] = {
        clave: disp.shell("getprop", propiedad).strip() for clave, propiedad in {
            "modelo": "ro.product.model", "android": "ro.build.version.release",
            "api": "ro.build.version.sdk", "avd": "ro.boot.qemu.avd_name", "huella": "ro.build.fingerprint"}.items()
    }

    # 1. Entorno controlado: instalación y datos de la aplicación vacíos antes de comenzar.
    disp.ejecutar("install", "-r", opciones.apk)
    disp.shell("pm", "clear", PAQUETE)
    disp.shell("am", "start", "-W", "-n", ACTIVIDAD)
    time.sleep(2)
    pid_inicial = disp.pid()
    datos["pid_inicial"] = pid_inicial
    verificar(resultados, "Proceso inicial en ejecución", pid_inicial != "")

    # 2-3. Registro y selección de un cliente ficticio.
    disp.pestana("Clientes")
    disp.escribir("Nombre", CLIENTE)
    disp.escribir("Correo electrónico", CORREO)
    disp.ocultar_teclado()
    disp.tocar("Guardar cliente")
    disp.esperar("Aceptar")
    disp.tocar("Aceptar")
    disp.esperar_ausencia("Aceptar")
    time.sleep(1.5)
    disp.ocultar_teclado()
    verificar(resultados, "Cliente seleccionado antes del reinicio",
              disp.tocar_hasta(CLIENTE, f"Seleccionado: {CLIENTE} ({CORREO})"))

    # 4-5. Compra confirmada, importes y existencias resultantes.
    disp.pestana("Productos")
    disp.tocar(descripcion=f"Agregar {COMPRADO} al carrito")
    disp.esperar(f"Se agregó {COMPRADO} al carrito.")
    disp.pestana("Carrito")
    verificar(resultados, "Pedido PED-001 confirmado", disp.tocar_hasta("Confirmar pedido", "Pedido PED-001 confirmado."))
    disp.pestana("Pedidos")
    verificar(resultados, "Total del pedido antes del reinicio", disp.contiene("Total confirmado: $7.021 CLP"))
    disp.captura("01-pedido-antes-del-reinicio")

    # 6. Artículo adicional en el carrito pendiente.
    disp.pestana("Productos")
    disp.tocar(descripcion=f"Agregar {PENDIENTE} al carrito")
    disp.esperar(f"Se agregó {PENDIENTE} al carrito.")
    disp.pestana("Carrito")
    verificar(resultados, "Carrito pendiente antes del reinicio", disp.contiene("Unidades en el carrito: 1"))
    disp.captura("02-carrito-antes-del-reinicio")
    datos["base_antes"] = leer_base(disp)

    # 7-8. Finalización del proceso en segundo plano y comprobación.
    disp.shell("input", "keyevent", "KEYCODE_HOME")
    time.sleep(2)
    disp.shell("am", "kill", PAQUETE)
    time.sleep(2)
    pid_tras_finalizar = disp.pid()
    datos["pid_tras_finalizar"] = pid_tras_finalizar
    datos["mecanismo"] = "am kill"
    verificar(resultados, "Proceso finalizado tras am kill", pid_tras_finalizar == "")
    datos["ps_tras_finalizar"] = disp.shell("ps", "-A", "-o", "PID,NAME", permitir_error=True).count(PAQUETE)

    # 9-10. Nuevo inicio y nueva instancia del proceso.
    disp.shell("am", "start", "-W", "-n", ACTIVIDAD)
    time.sleep(2)
    pid_final = disp.pid()
    datos["pid_final"] = pid_final
    verificar(resultados, "Nuevo proceso con PID distinto", pid_final != "" and pid_final != pid_inicial)

    # 11-16. Recuperación de los datos.
    disp.pestana("Clientes")
    verificar(resultados, "Cliente registrado recuperado", disp.contiene("Clientes registrados: 1"))
    verificar(resultados, "Selección de cliente recuperada", disp.contiene(f"Seleccionado: {CLIENTE} ({CORREO})"))
    verificar(resultados, "Resumen de pedidos recuperado", disp.contiene("Pedidos confirmados: 1"))
    disp.captura("03-clientes-tras-el-reinicio")
    disp.pestana("Pedidos")
    verificar(resultados, "Pedido histórico recuperado", disp.contiene("PED-001"))
    verificar(resultados, "Importe histórico recuperado", disp.contiene("Total confirmado: $7.021 CLP"))
    disp.captura("04-pedido-tras-el-reinicio")
    disp.pestana("Carrito")
    verificar(resultados, "Carrito pendiente recuperado", disp.contiene("Unidades en el carrito: 1"))
    verificar(resultados, "Producto pendiente recuperado", disp.contiene(PENDIENTE, parcial=True))
    disp.captura("05-carrito-tras-el-reinicio")

    base = leer_base(disp)
    datos["base_despues"] = base
    existencias = {nombre: existencias for nombre, _, existencias in base["productos"]}
    verificar(resultados, "Catálogo inicial sin duplicados", len(base["productos"]) == 5)
    verificar(resultados, "Un cliente, sin duplicados", len(base["clientes"]) == 1)
    verificar(resultados, "Un pedido con una línea", len(base["pedidos"]) == 1 and len(base["lineas_pedido"]) == 1)
    verificar(resultados, "Importes históricos exactos",
              bool(base["pedidos"]) and base["pedidos"][0][2:] == ("0.19", 5900, 0, 1121, 7021))
    verificar(resultados, "Existencias actualizadas", existencias.get(COMPRADO) == 9 and existencias.get(PENDIENTE) == 15)
    verificar(resultados, "Carrito pendiente persistido", base["carrito"] == [(PENDIENTE, 1)])
    verificar(resultados, "Selección persistida",
              bool(base["clientes"]) and base["sesion"] == [(1, base["clientes"][0][0])])
    verificar(resultados, "Base idéntica antes y después del reinicio", datos["base_antes"] == base)

    datos["fin"] = datetime.datetime.now().astimezone().isoformat(timespec="seconds")
    datos["comprobaciones"] = resultados
    with open(os.path.join(opciones.salida, "resultado.json"), "w", encoding="utf-8", newline="\n") as archivo:
        json.dump(datos, archivo, ensure_ascii=False, indent=2)
    fallidas = [r for r in resultados if r["resultado"] != "aprobada"]
    print(f"{len(resultados) - len(fallidas)} aprobadas, {len(fallidas)} fallidas")
    return 1 if fallidas else 0


if __name__ == "__main__":
    sys.exit(main())
