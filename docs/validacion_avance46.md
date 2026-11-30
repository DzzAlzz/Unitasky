# Validación técnica — UniTasky, Avance 46

## Alcance

Base: UniTasky_Avance45.zip. Se incorpora la subida de sesiones de enfoque guardadas y la eliminación de las sesiones asociadas al borrar una tarea. No se añaden pantallas, dependencias, edición directa del historial ni descarga de registros desde la nube. SQLite sigue siendo la fuente principal. El código de ModoEnfoqueActivity y el modelo de sesión permanecen intactos; se reutiliza su protección contra guardados simultáneos. Se solicita la sincronización después del guardado local y al consultar el historial.

## SQLite

La migración 8 añade `sync_id` y `sesiones_enfoque_sync_pendiente`. Los triggers registran altas y bajas en la misma transacción que la escritura local. Las bajas de sesiones se capturan antes de eliminar la tarea, y conservan propietario e identificador de tarea aunque esta ya no exista. El coordinador procesa primero altas/ediciones de asignaturas, después bajas de sesiones, cambios de tareas, altas de sesiones y bajas de asignaturas. Una confirmación remota retira solo la revisión enviada. Las sesiones históricas sin tarea/propietario identificable o con duración no positiva se conservan localmente, sin subirlas.

## Comprobaciones ejecutadas en el entorno de preparación

| Prueba | Resultado |
|---|---|
| Análisis sintáctico de 31 fuentes Java con JavacTask (Java 17) | Correcto; no equivale a compilación Android |
| Imports internos del proyecto | Revisados |
| Parseo de 31 XML | Correcto; no equivale a enlace de recursos Android |
| SQL real de los tres SyncStore, extraído mediante una implementación mínima de SQLiteDatabase | Ejecutado en SQLite de escritorio |
| Migraciones 5→8, 6→8 y 7→8 con datos de prueba | Conservación de filas, IDs y colas anteriores comprobada |
| Creación de esquema nuevo y preparación de las tres colas | Comprobada |
| Sesiones históricas con propietario, alta y rollback | Comprobados |
| Baja de sesión y tarea en transacción, separación de propietarios, confirmación antigua y reapertura de la base | Comprobados |
| Ficheros originales | Todos conservados; XML, Manifest, Gradle (excepto nombre del proyecto), google-services.json y ModoEnfoqueActivity sin cambios |
| Reglas de seguridad | Inspección estática; reglas del Avance 45 intactas, bloque de sesiones añadido |
| `./gradlew --offline :app:assembleDebug` | Intentado: el wrapper no pudo descargar Gradle 8.9 (`UnknownHostException: services.gradle.org`). No se obtuvo BUILD SUCCESSFUL |
| Firebase real y reglas en emulador de Firebase | No ejecutados |

Las pruebas SQL utilizan datos sintéticos en SQLite de escritorio; no prueban por sí solas las Activities, los SDK ni la interacción real con Firebase. Los reintentos usan el mismo coordinador y una cola persistente; no hay garantía de sincronización con la aplicación cerrada ni restauración multidispositivo. La prueba de reglas se debe completar en Firebase.

## Pruebas pendientes en Android Studio y Firebase

1. Publicar el contenido completo de `docs/firebase/firestore_rules_avance46.txt` en el proyecto existente. No crear otra cuenta ni otra base.
2. Gradle Sync y `:app:assembleDebug`. Instalar encima de la versión previa usando la misma firma y emulador, sin borrar datos.
3. Iniciar sesión con la cuenta existente; comprobar perfil, asignaturas, tareas y sesiones históricas. Entrar en Inicio y en Historial. Verificar en Firestore la ruta `usuarios/{uid}/sesiones_enfoque/{sync_id}`.
4. Seleccionar una tarea, iniciar el temporizador, pausar/reanudar (incluido sensor si disponible), guardar. Verificar que se crea una sola sesión local y un documento remoto. Comparar duración en segundos, fecha original y `tarea_sync_id` con el documento de la tarea. Pulsar guardar repetidamente y probar ciclo de vida, sin generar un nuevo registro accidental.
5. Con sesión ya autenticada, desconectar Internet, guardar una sesión, cerrar y volver a abrir; restablecer Internet y abrir Inicio/Historial. Verificar que se conserva localmente y aparece una única vez en Firestore después de la confirmación.
6. Eliminar una tarea de prueba que tenga sesiones, también sin conexión; comprobar que desaparezcan sus sesiones del historial y luego de la nube, sin reaparecer al reintentar. No eliminar tareas reales para la prueba.
7. Comprobar que otro usuario autenticado no pueda consultar o escribir documentos del primero. Verificar que repetir el mismo documento de sesión sea permitido y modificar sus datos sea denegado por las reglas.
8. Probar registro e inicio de sesión, resumen académico, próximas entregas, altas/ediciones/bajas de asignaturas y tareas, cierre de sesión, historial y sensor de proximidad (incluido dispositivo sin sensor).

No se afirma haber superado estas pruebas en el emulador ni en el servicio real.
