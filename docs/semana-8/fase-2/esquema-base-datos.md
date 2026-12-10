# Esquema de base de datos

Esquema de Room versión 1 de `BaseDatosClinica`, archivo `veterinaria.db`. La definición exportada por Room, con su `identityHash` (`bfe25e2a57b41ec1ff2d0722013fa7f7`), está versionada en [`app/schemas/cl.duoc.veterinariaapp.persistencia.BaseDatosClinica/1.json`](../../../app/schemas/cl.duoc.veterinariaapp.persistencia.BaseDatosClinica/1.json). Las entidades se definen en [`Entidades.kt`](../../../app/src/main/java/cl/duoc/veterinariaapp/persistencia/Entidades.kt).

## Diagrama de entidades y relaciones

```mermaid
erDiagram
    productos ||--o| carrito : "tiene línea pendiente"
    productos ||--o{ lineas_pedido : "referenciado por"
    clientes ||--o{ pedidos : "confirma"
    pedidos ||--|{ lineas_pedido : "contiene"
    clientes |o--o| sesion : "seleccionado en"

    productos {
        INTEGER id PK
        TEXT nombre
        TEXT clave_nombre "UNIQUE con categoria"
        TEXT categoria "UNIQUE con clave_nombre"
        INTEGER precio_neto "CLP enteros"
        INTEGER existencias
    }
    clientes {
        INTEGER id PK
        TEXT nombre
        TEXT telefono
        TEXT correo
        TEXT direccion
        TEXT clave_nombre "UNIQUE con clave_correo"
        TEXT clave_correo "UNIQUE con clave_nombre"
    }
    carrito {
        INTEGER producto_id PK,FK
        INTEGER cantidad
        INTEGER orden
    }
    pedidos {
        INTEGER id PK
        INTEGER numero "UNIQUE"
        INTEGER cliente_id FK
        TEXT fecha "ISO-8601"
        TEXT tasa_iva "decimal exacto"
        INTEGER subtotal
        INTEGER descuento
        INTEGER impuesto
        INTEGER total
        INTEGER descuento_promocional
    }
    lineas_pedido {
        INTEGER pedido_id PK,FK
        INTEGER posicion PK
        INTEGER producto_id FK
        TEXT nombre_producto
        TEXT categoria
        INTEGER precio_unitario
        INTEGER cantidad
        INTEGER subtotal
        INTEGER aplica_descuento
        INTEGER descuento
    }
    sesion {
        INTEGER id PK "siempre 1"
        INTEGER cliente_seleccionado_id FK "ON DELETE SET NULL"
    }
```

## Tablas

| Tabla | Conserva | Clave primaria | Restricciones e índices | Operaciones que los usan |
|---|---|---|---|---|
| `productos` | Catálogo y existencias | `id` autoincremental | Único (`clave_nombre`, `categoria`) | Registro con detección de duplicados, búsqueda por identidad, descuento de existencias |
| `clientes` | Fichas de clientes normalizadas | `id` autoincremental | Único (`clave_nombre`, `clave_correo`) | Registro con detección de duplicados, búsqueda por identidad |
| `carrito` | Carrito pendiente | `producto_id` | Clave foránea a `productos` | Una línea por producto; `orden` conserva el orden de incorporación |
| `pedidos` | Pedidos confirmados e importes aplicados | `id` autoincremental | Único `numero`; índice y clave foránea `cliente_id` | Numeración `PED-NNN`, historial por número |
| `lineas_pedido` | Desglose histórico por línea | (`pedido_id`, `posicion`) | Claves foráneas a `pedidos` y `productos`; índice `producto_id` | Reconstrucción del detalle del pedido |
| `sesion` | Cliente seleccionado | `id` (fila única `1`) | Clave foránea a `clientes` con `ON DELETE SET NULL`; índice | Selección compartida |

Room activa `PRAGMA foreign_keys` al abrir la base. No se definieron estructuras para funcionalidades no autorizadas (agenda, citas, sincronización).

## Identidad y duplicados

Las reglas de identidad del dominio se conservan:

- Un producto se identifica por su nombre normalizado y su categoría (`Producto.equals`).
- Un cliente se identifica por su nombre y su correo normalizados (`Cliente.equals`).

Las columnas `clave_*` se calculan con `claveIdentidad` de `:utilidades`, la misma función que usa la igualdad del dominio: recorta, reduce los espacios internos y convierte a minúsculas. Los índices únicos aplican así la misma regla en la base, incluso frente a inserciones concurrentes. Un intento duplicado no modifica la ficha existente, como en la implementación en memoria. Los identificadores `id` son estables: no se reutilizan ni cambian al reabrir la base.

## Precisión monetaria

- Los importes son pesos chilenos enteros (`Long` en el dominio) y se guardan como `INTEGER` de SQLite, entero con signo de 64 bits. La conversión es exacta en todo el rango de `Long`.
- La tasa de IVA aplicada (`0.19`) se guarda como texto producido por `BigDecimal.toPlainString()` y se recupera con `BigDecimal` sin pérdida.
- No se usan columnas `REAL` ni cálculos de punto flotante binario. Los cálculos siguen en `:datos`, con aritmética entera exacta y `BigDecimal` para IVA y promociones.

## Inmutabilidad histórica

Cada fila de `lineas_pedido` copia el nombre, la categoría y el precio unitario del producto, además de cantidad, subtotal, aplicación y monto del descuento. Cada fila de `pedidos` copia los importes totales y la tasa. Un pedido confirmado se reconstruye con `Pedido.restaurar` a partir de esas copias, sin recalcular importes ni consultar el catálogo vigente. Una modificación posterior del producto no altera el pedido (P17).

## Redundancias evitadas

- Las existencias son una columna de `productos`, con una sola fila por producto, en lugar de una tabla separada con relación uno a uno.
- La cotización del carrito no se guarda: se calcula al leer, con los precios vigentes, igual que en la implementación en memoria.
- Los totales de `resumen` (clientes y pedidos) se obtienen con `COUNT(*)`.
- Las copias de producto en `lineas_pedido` son intencionales: representan el estado histórico, no el vigente.
