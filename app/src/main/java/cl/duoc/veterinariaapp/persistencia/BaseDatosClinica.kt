package cl.duoc.veterinariaapp.persistencia

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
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
        SesionEntidad::class,
        CitaEntidad::class
    ],
    version = 3,
    exportSchema = true
)
internal abstract class BaseDatosClinica : RoomDatabase() {
    abstract fun clinica(): ClinicaDao

    companion object {
        /**
         * Construye la base de datos sin abrirla. El archivo se crea o se abre en el primer acceso,
         * que ocurre fuera del hilo principal. No se habilitan consultas en el hilo principal ni la
         * migración destructiva: cada cambio de esquema requiere una migración explícita. Una base de
         * la versión 1 se actualiza con [MIGRACION_1_2] y [MIGRACION_2_3] al abrirse.
         */
        fun crear(contexto: Context, nombre: String = NOMBRE_BASE_DATOS): BaseDatosClinica =
            Room.databaseBuilder(contexto.applicationContext, BaseDatosClinica::class.java, nombre)
                .addMigrations(MIGRACION_1_2, MIGRACION_2_3)
                .addCallback(InicializacionCatalogo)
                .build()
    }
}

/**
 * Migración del esquema 1 (Fase 2) al 2 (Fase 4): crea la tabla `citas` y sus índices. No modifica ni
 * copia las tablas comerciales, por lo que productos, existencias, clientes, carrito, selección,
 * pedidos y líneas de pedido se conservan intactos. Room la ejecuta dentro de una transacción y, al
 * terminar, valida que el esquema resultante coincida con el de la versión 2; si algo falla, la
 * transacción se revierte y la base conserva la versión 1.
 *
 * Las sentencias coinciden con las que Room genera para [CitaEntidad] (`schemas/.../2.json`).
 */
internal val MIGRACION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `citas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`cliente_id` INTEGER NOT NULL, `mascota` TEXT NOT NULL, `motivo` TEXT NOT NULL, " +
                "`inicio` INTEGER NOT NULL, `duracion_minutos` INTEGER NOT NULL, `estado` TEXT NOT NULL, " +
                "`observaciones` TEXT, FOREIGN KEY(`cliente_id`) REFERENCES `clientes`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE RESTRICT )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_citas_cliente_id` ON `citas` (`cliente_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_citas_estado_inicio` ON `citas` (`estado`, `inicio`)")
    }
}

/**
 * Migración del esquema 2 (Fase 4) al 3 (Fase 5): agrega a `pedidos` la columna `estado`. Los pedidos
 * existentes ya estaban confirmados y la versión anterior no registraba avances posteriores, por lo
 * que reciben `CONFIRMADO` mediante el valor por defecto; no se generan avisos retroactivos. No se
 * modifica ninguna otra columna ni tabla: importes, líneas, existencias y citas se conservan.
 */
internal val MIGRACION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `pedidos` ADD COLUMN `estado` TEXT NOT NULL DEFAULT 'CONFIRMADO'")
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
