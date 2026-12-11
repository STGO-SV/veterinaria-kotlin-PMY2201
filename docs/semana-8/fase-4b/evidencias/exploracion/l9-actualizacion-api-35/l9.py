import sys, time, json
sys.path.insert(0, r"<repositorio>/docs/semana-8/herramientas")
from supervivencia_proceso import Dispositivo, PAQUETE
from navegacion_fase4b import Navegacion, VER
adb, serial, antes, despues, salida = sys.argv[1:6]
d = Dispositivo(adb, serial, salida); v = Navegacion(d, salida)
d.ejecutar("install", "-r", antes); d.shell("am", "force-stop", PAQUETE); time.sleep(2)
v.am_start(*VER); v.esperar_superior("cl.duoc.veterinariaapp/.MainActivity", 15)
v.abrir_agenda()
print("antes", v.instantanea("L9", "antes-de-actualizar"))
d.shell("input", "keyevent", "KEYCODE_HOME"); time.sleep(2)
d.ejecutar("install", "-r", despues); time.sleep(3)
print("tras-actualizar", v.instantanea("L9", "tras-actualizar"))
v.pulsar_icono(); time.sleep(3)
print("tras-icono", v.instantanea("L9", "tras-icono"))
