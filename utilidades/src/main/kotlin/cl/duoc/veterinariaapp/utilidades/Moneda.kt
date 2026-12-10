package cl.duoc.veterinariaapp.utilidades

/**
 * Formatea [monto], expresado en pesos chilenos (CLP) enteros, con separador de miles `.` y el
 * sufijo ` CLP`; por ejemplo, `5900` se presenta como `$5.900 CLP`. No aplica conversión de unidades.
 */
fun pesos(monto: Long): String = "$" + monto.toString().reversed().chunked(3).joinToString(".").reversed() + " CLP"
