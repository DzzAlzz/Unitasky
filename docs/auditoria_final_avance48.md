# Auditoría final — UniTasky, Avance 48

## Alcance y resultado

Base: `UniTasky_Avance47.zip`. Cierre académico sin nuevas pantallas, tablas ni dependencias. El código de aplicación y sus recursos se conservan sin modificaciones; SQLite sigue en versión 8. Los cambios son de nombre de proyecto, documentación, exclusiones de Git y copia de las reglas finales. No se modifica GitHub ni se publican reglas automáticamente.

## Revisión de arquitectura y seguridad

| Componente | Resultado de revisión de código |
|---|---|
| Authentication y sesión | Main/Login/Inicio comprueban UID y asociación local al restaurar una sesión. Registro crea cuenta Firebase y vínculo SQLite; el perfil no bloquea indefinidamente el registro. Cierre de sesión elimina estado local y cierra Firebase. Las pruebas de cambio de cuenta real quedan pendientes. |
| Perfil Firestore | `FirestoreProfileHelper` construye únicamente uid, nombre, correo y dos timestamps de servidor; no envía hashes ni contraseñas. Comprueba existencia en servidor y cuenta actual. |
| SQLite y repositorio | `DatabaseHelper` v8 y `UniTaskyContract` definen los campos. `TareaRepository` captura identidad de pantalla, valida asociación por UID antes de CRUD, ejecuta operaciones asíncronas y solicita sincronización después de cambios. Consultas de colas parametrizadas y confirmaciones por revisión. |
| Colas | Los tres SyncStore usan triggers para persistir cambios, IDs hexadecimales estables y revisiones. Las operaciones de baja sobreviven sin la fila original. El coordinador procesa hasta 50 operaciones por lote, por UID, con un envío activo y espera progresiva de 30 a 900 s. |
| Relaciones | Eliminar una asignatura desvincula sus tareas; eliminar una tarea elimina sus sesiones. Se realizan transacciones locales. Las referencias remotas usan `asignatura_sync_id` y `tarea_sync_id`. |
| Firestore | Las reglas conservadas limitan el acceso a usuarios autenticados propietarios de la ruta y validan campos/tipos/IDs de las escrituras. No hay acceso público. Perfil no admite eliminación; sesiones permiten actualización solo idéntica y baja por eliminación de tarea. |
| Manifest y pantalla | MainActivity es la única Activity exportada; allowBackup=false, permiso INTERNET, sensor opcional. Login y Registro conservan FLAG_SECURE. |
| Sesión local | SharedPreferences conserva estado e ID local, no credenciales. Los logs del coordinador y repositorio no incluyen valores de consultas; no se identificaron escrituras de tokens o hashes a Firestore. |
| Enfoque | Temporizador, pausa, reanudación, sensor y ciclo de vida conservados. `guardandoSesion` impide dobles guardados concurrentes de la pantalla; la escritura remota se solicita tras persistir la sesión. |
| Gradle | Se conservan AGP 8.7.3, Gradle 8.9, Java 17, SDK 35, minSdk 29, BoM y dependencias anteriores. |

## Orden de envío y límites

El coordinador selecciona altas/ediciones de asignaturas, bajas de sesiones, operaciones de tareas, altas de sesiones y finalmente bajas de asignaturas. La selección local se hace en transacción; tras éxito remoto retira únicamente la revisión enviada. Un cambio posterior conserva su cola. No existe atomicidad global entre todos los lotes remotos y las reglas no comprueban la existencia de cada documento referenciado. Se requiere validar la consistencia eventual en las pruebas reales.

## Riesgos y limitaciones conservados

- El SHA-256 local sin sal y la cuenta inicial de demostración son mecanismos heredados, no adecuados para una aplicación de producción. Firebase Authentication sigue siendo necesario para un nuevo inicio de sesión. No mostrar hashes ni datos de terceros en la evaluación; usar registros de prueba.
- La nube es complementaria: no existe descarga/restauración multidispositivo ni resolución de conflictos. No borrar los datos locales pensando que la nube permitirá recuperarlos.
- Si el SDK mantiene una escritura pendiente sin respuesta, el coordinador espera su confirmación; las operaciones permanecen en SQLite. Un lote con un documento rechazado puede demorar operaciones posteriores. El backoff limita intentos, no garantiza entrega ni cuota disponible. No se garantiza sincronización con la app cerrada.
- El perfil se comprueba durante el inicio de sesión; si no pudo crearse, volver a iniciar sesión con conexión. La existencia de subcolecciones no demuestra por sí sola que el documento de perfil exista.
- Registros históricos sin propietario/tarea válidos se conservan localmente sin adjudicarlos a otro usuario. No se modifica la estructura histórica para corregir datos no observados.
- No se verificó la ejecución Android, la firma de instalación, el comportamiento del sensor real, el emulador de reglas ni las solicitudes Firebase reales. No se declara seguridad absoluta ni compilación exitosa.

No se identificó, dentro del alcance de las comprobaciones estáticas y SQL efectuadas, un error que exigiera modificar el código del Avance 47. Los riesgos indicados se documentan sin agregar funcionalidades. Véase `validacion_final_avance48.md`.
