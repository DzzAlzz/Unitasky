# Guía breve de demostración — UniTasky Avance 48

## Preparación

Abrir el proyecto en Android Studio, comprobar que compila, usar el emulador o dispositivo habitual, conservar la instalación y publicar previamente `firebase/firestore_rules_final.txt` en el proyecto Firebase `unitasky-4f9986dd`. Tener abierta la consola y GitHub. No crear colecciones a mano. Usar datos de prueba y no exponer contraseñas ni hashes.

## Demostración sugerida

| Paso | Acción | Qué explicar |
|---|---|---|
| 1 | Abrir UniTasky e iniciar sesión con la cuenta existente. | Firebase Authentication autentica; SQLite mantiene la identidad local vinculada. |
| 2 | Firebase Console → Authentication → Usuarios. | Mostrar usuario y UID, evitando divulgar datos innecesarios. |
| 3 | Firestore → Datos → usuarios → documento UID. | Mostrar perfil: uid, nombre, correo y fechas. |
| 4 | Registrar asignatura de prueba, por ejemplo Programación Android. | Se guarda primero en SQLite. Abrir la subcolección asignaturas y el documento creado. |
| 5 | Registrar tarea de prueba asociada a la asignatura. | Mostrar tareas y asignatura_sync_id, que referencia el documento de asignatura. |
| 6 | Editar la tarea y marcarla completada. | Actualizar Firestore; observar el mismo ID de documento y cambio de estado, no un duplicado. Si el enfoque solo permite pendientes, crear otra tarea pendiente para el siguiente paso. |
| 7 | Abrir Modo Enfoque, seleccionar tarea, iniciar, pausar y guardar una sesión con tiempo mayor a cero. | Sensor opcional y guardado local; no se envía cada segundo. Mostrar historial. |
| 8 | Firestore → usuarios → UID → sesiones_enfoque. | Mostrar fecha, duración en segundos y tarea_sync_id. Las tres subcolecciones aparecen cuando tienen documentos confirmados. |
| 9 | Mostrar cambios desde la app y su reflejo en Firebase. | SQLite es la fuente principal; Firestore es complementario, con cola y confirmación remota. |
| 10 | Android Studio → View → Tool Windows → App Inspection → Database Inspector. | Elegir proceso com.example.unitasky, abrir unitasky.db y mostrar asignaturas, tareas, sesiones_enfoque y colas. Evitar mostrar la columna password. |
| 11 | Firestore → Reglas. | Mostrar la condición request.auth.uid == uid, validación de campos y ausencia de reglas públicas. No afirmar que sustituye pruebas de aislamiento. |
| 12 | GitHub → ramas y main (después de la integración). | Mostrar avances individuales y versión definitiva. |

## Explicación oral sugerida

“UniTasky organiza las actividades académicas y permite registrar sesiones de enfoque. Utilizamos SQLite como almacenamiento principal, por lo que una sesión válida puede seguir trabajando localmente sin conexión. Firebase Authentication identifica al usuario mediante un UID. Los cambios académicos se guardan primero en SQLite y se encolan para enviarse a Firestore. Cada documento tiene un identificador estable, y las reglas limitan el acceso a su propietario. Esta implementación es de subida a la nube, no de restauración o sincronización bidireccional entre dispositivos.”

Si una escritura tarda, explicar que está pendiente y revisar la conexión, la cuenta, reglas y cola local. No crear el documento manualmente ni declarar éxito si no se refleja en Firestore. Como prueba adicional, utilizar modo avión con sesión válida, guardar una tarea, reconectar y comprobar la subida. No desinstalar ni borrar datos para probar sin conexión.
