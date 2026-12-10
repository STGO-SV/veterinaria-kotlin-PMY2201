package cl.duoc.veterinariaapp.persistencia

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import cl.duoc.veterinariaapp.datos.catalogoInicial
import cl.duoc.veterinariaapp.utilidades.claveIdentidad

/** Nombre del archivo productivo, ubicado en el almacenamiento privado de la aplicación. */
internal const val NOMBRE_BASE_DATOS = "veterinaria.db"

@Database(
    entities = [
        ProductoEntidad::class,
        ClienteEntidad::class,
        LineaCarritoEntidad::class,
        PedidoEntidad::class,
        LineaPedidoEntidad::class,
        SesionEntidad::class
    ],
    version = 1,
    exportSchema = true
)
internal abstract class BaseDatosClinica : RoomDatabase() {
    abstract fun clinica(): ClinicaDao

    companion object {
        /**
         * Construye la base de datos sin abrirla. El archivo se crea o se abre en el primer acceso,
         * que ocurre fuera del hilo principal. No se habilitan consultas en el hilo principal ni la
         * migración destructiva: un cambio de esquema futuro requerirá una migración explícita.
         */
        fun crear(contexto: Context, nombre: String = NOMBRE_BASE_DATOS): BaseDatosClinica =
            Room.databaseBuilder(contexto.applicationContext, BaseDatosClinica::class.java, nombre)
                .addCallback(InicializacionCatalogo)
                .build()
    }
}

/**
 * Inicialización controlada de los datos de demostración.
 *
 * `onCreate` se ejecuta una sola vez, cuando el archivo se crea, dentro de la misma transacción
 * que crea el esquema y bajo el bloqueo de apertura de SQLite. Una base existente nunca se vuelve a
 * inicializar, aunque su catálogo quede vacío; por eso la ausencia de productos no se usa como
 * criterio. `CONFLICT_IGNORE` y las claves únicas impiden además cualquier duplicado.
 */
internal object InicializacionCatalogo : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        for ((producto, existencias) in catalogoInicial()) {
            val fila = ContentValues().apply {
                put("nombre", producto.nombre)
                put("clave_nombre", claveIdentidad(producto.nombre))
                put("categoria", producto.categoria.name)
                put("precio_neto", producto.precio)
                put("existencias", existencias)
            }
            db.insert("productos", SQLiteDatabase.CONFLICT_IGNORE, fila)
        }
        val sesion = ContentValues().apply {
            put("id", ID_SESION)
            putNull("cliente_seleccionado_id")
        }
        db.insert("sesion", SQLiteDatabase.CONFLICT_IGNORE, sesion)
    }
}
