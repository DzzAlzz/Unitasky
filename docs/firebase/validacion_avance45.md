# Validación técnica — UniTasky Avance 45

## Cambios y alcance

Base: ZIP original Avance 44. Se mantienen `com.example.unitasky`, Java 17, minSdk 29, SDK 35, dependencias Gradle, Manifest, layouts, configuración de Firebase, documentación anterior y las cuatro tablas académicas. Se agrega únicamente la subida de tareas y la coordinación de las colas académicas. Las sesiones de enfoque siguen locales. Se mantiene el comportamiento de borrar una asignatura: sus tareas permanecen sin asociación.

## Validación ejecutada en el entorno de generación

| Comprobación | Resultado |
|---|---|
| Análisis sintáctico de 29 archivos Java mediante JavacTask.parse, Java 17 | Correcto; no equivale a compilación Android |
| 31 XML bien formados | Correcto; no equivale a enlazado AAPT |
| SQL de las dos clases de cola extraído mediante ejecución Java con stub SQLiteDatabase | Correcto |
| Ejecución de ese SQL con SQLite de Python sobre datos de prueba | Correcto |
| Migraciones 6→7, 5→7 y preparación de base nueva | Correcto en SQLite de prueba |
| Conservación de usuarios, tareas, sesiones, IDs y cola de asignaturas | Correcto en SQLite de prueba |
| Alta, cambio de estado, prioridad, fecha, edición y última revisión | Correcto en SQLite de prueba |
| Desvinculación de tareas al borrar una asignatura | Correcto en SQLite de prueba |
| Eliminación de tarea y persistencia de la operación tras reabrir la base | Correcto en SQLite de prueba |
| Confirmación por revisión y filtrado por usuario/UID | Correcto en SQLite de prueba |
| Gradle :app:assembleDebug --no-daemon | No completado: UnknownHostException services.gradle.org al descargar Gradle 8.9 |
| Compilación Android, ejecución de Activities, reglas con emulador Firebase y escritura real en Firestore | Pendiente; no comprobado en este entorno |

Las pruebas SQLite reproducen el esquema y las sentencias de las migraciones y CRUD; no ejecutan Android SQLiteOpenHelper ni el SDK Firebase. Las reglas se revisaron estáticamente, no se publicaron ni ejecutaron. No se afirma BUILD SUCCESSFUL.

## Pruebas manuales pendientes

1. Publicar las reglas completas de `firestore_rules_avance45.txt` en el proyecto existente. Instalar sobre la versión anterior con la misma firma y sin eliminar datos.
2. Entrar con el usuario existente; verificar que el dashboard, filtros, próximas entregas y asignaturas conservan sus registros. Revisar las dos subcolecciones en Firestore.
3. Crear una tarea de prueba vinculada a una asignatura; comprobar que `asignatura_sync_id` apunta al ID del documento real de la asignatura. Editar título, descripción, prioridad, fecha y asociación; verificar el mismo documento. Completar la tarea y verificar `estado`. No añadir un botón nuevo para revertir estado si la versión anterior no lo tenía.
4. Eliminar una tarea de prueba y comprobar que su documento desaparece y sus sesiones locales se eliminan según el comportamiento previo. Crear una asignatura de prueba con una tarea y eliminar solo la asignatura: la tarea debe permanecer con las dos referencias nulas.
5. Con sesión iniciada, desactivar la conexión; crear, editar varias veces y eliminar registros. Cerrar/reabrir la aplicación, reconectar y comprobar que los cambios finales se reflejan sin documentos duplicados y que las eliminaciones pendientes no reaparecen. Comprobar también un cambio mientras se envía un lote.
6. Cambiar a otro usuario y confirmar que solo visualiza sus propios registros. Probar con Firebase Emulator Suite o simulador de reglas el rechazo a acceso sin autenticar, a otro UID y a documentos de tareas con campos no permitidos. Verificar el funcionamiento del perfil y asignaturas anterior.
7. Probar Modo Enfoque y sensor, historial, cierre de sesión y reapertura. Estos flujos no se modificaron funcionalmente.

## Límites

Sincronización solo de subida, con SQLite como fuente principal. No hay descarga/restauración entre instalaciones, resolución de conflictos entre dispositivos ni sincronización garantizada con la aplicación cerrada. Las reglas de tareas validan campos y propiedad del UID, no garantizan por sí solas la existencia de la asignatura: el coordinador local ordena las operaciones y presupone que no se borran documentos manualmente en la nube. Una modificación permanente inválida o reglas no publicadas puede dejar un lote pendiente; el CRUD local sigue disponible. La publicación de reglas y las pruebas reales corresponden al entorno del usuario.
