# Auditoría de seguridad — Avance 47

Base: UniTasky_Avance46. Alcance: revisión y estabilización sin nuevas pantallas, dependencias ni cambios del esquema v8.

## Hallazgos y cambios

| Hallazgo en Avance 46 | Ajuste en Avance 47 |
|---|---|
| Las lecturas académicas utilizaban el usuario actual de SharedPreferences, no necesariamente el de la pantalla que abrió el repositorio. | TareaRepository captura UID e ID de pantalla y verifica la correspondencia SQLite antes de acceder a datos académicos. Devuelve resultados vacíos/seguros si no coincide. |
| LoginActivity recuperaba sesión por ID local sin comprobar UID; Main e Inicio podían navegar tras una respuesta antigua. | Recuperación por UID y comprobación adicional de sesión actual antes de navegar. Login verifica el UID esperado antes de iniciar sesión local. |
| El fallback de correo podía vincular una cuenta antigua sin demostrar la contraseña SQLite. | Se exige también la credencial local en el caso sin vínculo; no afecta a usuarios ya vinculados. Se mantiene el hash heredado. |
| El perfil podía esperar indefinidamente a una escritura de Firestore después de crear la cuenta. | Límite de 8 s para finalizar el registro local; respuesta tardía ignorada. Login reintenta el perfil. Se valida el UID y se usa lectura de servidor al comprobar existencia. |
| Reintentos fijos de 30 s y solicitudes de pantalla capaces de saltarse la espera programada. | Backoff 30, 60, 120, 240, 480, 900 s; un lote y una espera por UID. Se valida la identidad SQLite antes de procesar, y se reinicia el contador tras éxito o cola vacía. |
| El log de excepciones podía incluir valores de una consulta. | Mensaje genérico y clase de excepción sin detalles SQL ni stack trace. |
| Reglas de perfil solo comprobaban UID, sin lista de campos; ID de tarea/asignatura no se validaba. | Lista estricta y tipos del perfil; identificadores hexadecimales de 32 caracteres de asignaturas y tareas. Se preservan las reglas de sesiones y la propiedad de la ruta. |

## Controles conservados

- SQLiteOpenHelper v8 y migraciones acumuladas; triggers y confirmaciones por revisión. Los cambios y las bajas se registran en la misma transacción local. Los tombstones no dependen de que exista la fila académica.
- Los lotes se seleccionan por UID asociado a usuario local: altas/ediciones de asignaturas, bajas de sesiones, cambios de tareas, altas de sesiones, bajas de asignaturas. No se realizan escrituras por tick del temporizador ni evento del sensor.
- Manifest sin backup, solo MainActivity exportada, permiso INTERNET; sensor opcional. FLAG_SECURE en Login y Registro. SharedPreferences contiene estado e ID, no contraseña.
- Los documentos se escriben en rutas del UID autenticado; no se almacenan hashes, contraseñas ni tokens. El ID local es informativo; las referencias usan sync_id.
- Consultas de cola y confirmación parametrizadas; Cursor cerrado con try-with-resources o finally. El coordinador utiliza un ejecutor serial y lotes de hasta 50 operaciones, evitando repetir registros ya confirmados.

## Límites y riesgos pendientes

- SHA-256 sin sal y cuenta local inicial de demostración son legados de la base; no sustituyen Firebase Authentication ni constituyen protección fuerte ante extracción del almacenamiento local. Se conservan por compatibilidad. Para una aplicación de producción conviene eliminar credenciales de demostración y migrar a un esquema robusto o eliminar el hash local si no se necesita. La vinculación por contraseña local no verifica propiedad del correo ni convierte una credencial débil en segura.
- No hay sincronización bidireccional, restauración desde nube ni resolución de conflictos entre dispositivos. Los lotes separados proporcionan orden eventual, no atomicidad global. Si una escritura queda pendiente sin respuesta, el SDK mantiene la escritura y la cola SQLite queda intacta; la app no promete sincronizar estando cerrada. Tras un fallo permanente, los reintentos se mantienen espaciados mientras la sesión siga activa.
- No se ejecutó el emulador Android ni el emulador de reglas de Firestore, por lo que no se certifica el aislamiento remoto real, comportamiento de cambios de cuenta en vuelo, ni la estabilidad de ciclo de vida. Se deben probar estos escenarios antes de la entrega definitiva.
