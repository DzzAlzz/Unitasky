# UniTasky — Avance 48

UniTasky es una aplicación Android que desarrollé para organizar tareas y actividades académicas de una forma simple. La idea es tener en un solo lugar las asignaturas, fechas de entrega, prioridades, estados y sesiones de enfoque.

## Ficha del proyecto

- **Aplicación:** UniTasky
- **Entrega:** Avance 48 (cierre académico; pruebas Android/Firebase pendientes de ejecutar)
- **Alumno:** Denzel Álvarez
- **Asignatura:** Programación Android
- **Docente:** Leopoldo Rodríguez
- **Desarrollo:** Android nativo con Java y XML
- **Persistencia:** SQLite local + perfil, asignaturas, tareas y sesiones de enfoque en Cloud Firestore
- **Versión mínima:** Android 10 (`minSdk 29`)

## ¿Qué problema resuelve?

Durante el semestre se pueden acumular tareas de distintas asignaturas y no siempre es fácil recordar qué falta, qué fecha tiene cada entrega o qué actividades ya fueron completadas. UniTasky permite guardar y consultar esta información desde el teléfono y también registrar sesiones de enfoque asociadas a una tarea.

## Funcionalidades principales

- Registro e inicio de sesión mediante Firebase Authentication.
- Sesión interna vinculada con Firebase UID y `usuario_id` local.
- Dashboard con resumen académico.
- Crear, editar, eliminar y completar tareas, con sincronización a Cloud Firestore.
- Búsqueda, filtros y orden de tareas.
- Gestión de asignaturas con subida de altas, ediciones y eliminaciones a Cloud Firestore.
- Vista de próximas entregas.
- Modo Enfoque asociado a una tarea.
- Historial de sesiones de enfoque.
- Uso del sensor de proximidad para el Modo Enfoque.

## Tecnologías utilizadas

- Java 17
- XML
- Android Studio
- Gradle Groovy
- SQLite
- SQLiteOpenHelper
- Firebase Authentication
- Firebase UID
- Cloud Firestore (perfil básico, asignaturas, tareas y sesiones de enfoque)
- RecyclerView
- CardView
- ConstraintLayout
- SharedPreferences
- ExecutorService
- Sensor de proximidad


## Firebase Authentication, UID y Cloud Firestore

El Avance 48 conserva Firebase Authentication, el vínculo entre Firebase UID y el usuario local y las sincronizaciones de los avances 44, 45 y 46. SQLite sigue siendo la fuente principal de los datos académicos. Firestore mantiene una copia del perfil, las asignaturas, las tareas y las sesiones de enfoque guardadas de cada usuario.

```text
Firebase Authentication → firebase_uid
    ├── SQLite → usuario_id local → asignaturas / tareas / sesiones
    └── Firestore → usuarios/{firebase_uid} (perfil)
                       ├── asignaturas/{sync_id}
                       ├── tareas/{sync_id}
                       └── sesiones_enfoque/{sync_id}
```

El perfil conserva `uid`, `nombre`, `correo`, `fecha_creacion` y `ultima_actualizacion`. No se guardan contraseñas, hashes ni tokens en Firestore. Las asignaturas conservan `id`, `nombre` y `usuario_id`. Las tareas contienen `id`, `usuario_id`, `titulo`, `descripcion`, `tipo`, `fecha`, `prioridad`, `estado`, `asignatura_id` y `asignatura_sync_id`. La última referencia identifica el documento de asignatura en Firestore; `asignatura_id` y `usuario_id` son identificadores locales informativos. El propietario remoto se identifica exclusivamente por el UID de la ruta. Los dos campos de asignatura son `null` cuando no existe asociación.

### Avances 44 y 45: sincronización de asignaturas y tareas

- `TareaSyncStore` añade `sync_id` estable (32 caracteres hexadecimales) y una cola SQLite persistente. Se mantiene íntegra la cola del Avance 44 (`AsignaturaSyncStore`). Las migraciones incorporan los registros previos a las colas respectivas.
- Los triggers guardan altas, ediciones, cambios de estado, desvinculaciones y eliminaciones dentro de la transacción SQLite. Cada documento tiene una sola operación local pendiente con su última revisión. Se conserva la eliminación incluso al cerrar la aplicación.
- `AsignaturaFirestoreHelper` coordina los tres tipos de datos con un único `ScheduledExecutorService` y un lote activo por UID. `TareaFirestoreHelper` prepara las escrituras de tareas. Se procesan hasta 50 operaciones por lote: altas/ediciones de asignaturas, bajas de sesiones, cambios de tareas, altas de sesiones y al final bajas de asignaturas. Al eliminar una asignatura, sus tareas permanecen en SQLite y en la nube sin asignatura; al eliminar una tarea, sus sesiones locales se eliminan como antes y sus bajas se sincronizan antes de eliminar la tarea remota.
- Tras una confirmación de Firestore se retira únicamente la revisión enviada, de manera que un cambio local posterior sigue pendiente. Los documentos conservan su ID al editar y reintentar. No se usa el ID numérico local como ID del documento.
- Las operaciones de SQLite siguen utilizando el `ExecutorService` del repositorio. Los mensajes de CRUD confirman el guardado local, no la sincronización remota. La pérdida de conexión no bloquea las pantallas; Firestore reintenta sus escrituras al reconectar. Tras errores devueltos por Firebase se programa un reintento progresivo (30, 60, 120, 240, 480 y hasta 900 segundos) mientras la misma sesión esté activa. Un lote exitoso reinicia la espera. Entrar a Inicio, Mis asignaturas o Mis tareas y efectuar un CRUD también solicita la sincronización.
- Las consultas de la cola comprueban la relación entre `usuario_id` y `firebase_uid`; las reglas limitan las operaciones a la cuenta propietaria. Los cambios académicos se realizan con la identidad local validada de la pantalla.
- La sincronización es unidireccional (SQLite → Firestore), no una copia restaurable ni una sincronización completa entre dispositivos. Una instalación nueva no descarga datos de otra instalación. No se garantiza sincronización mientras la aplicación permanece cerrada.

### Avance 46: sincronización de sesiones de enfoque

- `SesionEnfoqueSyncStore` agrega un `sync_id` estable y una cola persistente. Las sesiones anteriores se encolan al migrar si tienen una tarea y propietario válidos; los registros sin vínculo válido se conservan localmente.
- `SesionEnfoqueFirestoreHelper` envía únicamente sesiones guardadas. Los documentos contienen `id`, `tarea_id`, `tarea_sync_id`, `usuario_id`, `fecha` (formato original `dd/MM/yyyy`) y `duracion_segundos` (entero en segundos). La referencia estable `tarea_sync_id` permite identificar la tarea remota sin depender del ID numérico local. El propietario se valida por el UID de la ruta.
- El temporizador, sensor y pantalla de enfoque no se modifican. Se inicia la sincronización después del guardado SQLite confirmado, al abrir Inicio o las listas académicas y al consultar el historial. No se envían eventos de sensor, pausas ni segundos del temporizador.
- Las sesiones no se editan desde la aplicación. La regla de actualización solo admite repetir los mismos datos para reintentos idempotentes. La baja se permite porque eliminar una tarea elimina sus sesiones; los triggers registran esa baja dentro de la misma transacción SQLite. Una confirmación antigua no retira una baja posterior.
- Las colas siguen pendientes hasta que Firestore confirma. No se requiere una conexión activa para guardar una sesión con la identidad local y Firebase ya autenticadas. No se implementa descarga desde la nube ni recuperación en otro dispositivo.

### Avance 47: seguridad y estabilidad integral

- Se mantienen SQLite versión 8, los triggers y las tres colas persistentes. No se modifica el esquema, el temporizador, el sensor, las pantallas ni las dependencias.
- Las lecturas y escrituras académicas del repositorio comprueban la cuenta de la pantalla, el UID autenticado y su asociación local. Al restaurar la sesión se comprueba también el UID; una cuenta antigua sin UID requiere comprobar su contraseña local antes de vincularla.
- El coordinador conserva lotes de hasta 50 operaciones y el orden por dependencias. Se evita iniciar otro lote del mismo UID durante un envío o una espera programada. Las confirmaciones eliminan solo la revisión que se envió. Los reintentos se espacian progresivamente hasta 15 minutos ante fallos repetidos.
- Se valida la cuenta antes de enviar el perfil y se comprueba su existencia contra el servidor; no se interpreta una ausencia en caché como un documento inexistente. Si la cuenta ya fue creada en Authentication y SQLite, el registro no espera indefinidamente por Firestore (límite de 8 segundos); el siguiente login vuelve a comprobar el perfil.
- Las reglas validan el propietario, los campos y tipos del perfil y los identificadores estables de los documentos académicos. No se permite acceso público. Se mantienen los permisos de las tres subcolecciones.
- Se conserva el hash local SHA-256 de compatibilidad de las versiones anteriores; no se considera almacenamiento robusto de contraseñas frente a extracción de SQLite. Firebase Authentication sigue siendo el requisito de inicio de sesión. No se envía el hash a la nube.
- La sincronización es de subida desde una instalación; no promete restauración multidispositivo ni ejecución con la app cerrada. El orden de lotes no implica atomicidad de todas las entidades en el servidor.
- Ver [auditoría de seguridad](./docs/auditoria_seguridad_avance47.md) y [validación técnica](./docs/validacion_avance47.md).

### Avance 48: cierre académico

Se conserva el código Java, los recursos XML, la base SQLite v8, la configuración Firebase y las dependencias del Avance 47. Este avance consolida la documentación y las reglas acumuladas, sin agregar nuevas funciones. Se revisó la sintaxis Java, recursos, Manifest, estructura de las escrituras y sentencias SQLite de migración/colas. La compilación Android y las pruebas reales de Firebase no pudieron ejecutarse en el entorno de revisión y deben comprobarse antes de la evaluación.

- [Auditoría final](./docs/auditoria_final_avance48.md)
- [Validación final](./docs/validacion_final_avance48.md)
- [Checklist de entrega](./docs/CHECKLIST_ENTREGA_FINAL.md)
- [Guía de demostración](./docs/GUIA_DEMOSTRACION_FIREBASE.md)

### Configuración y prueba en Firebase

1. Reutilizar el proyecto `unitasky-4f9986dd`, `app/google-services.json`, Firebase Authentication y la base `(default)`. No crear otro proyecto ni otra cuenta.
2. Abrir [Firestore de UniTasky](https://console.firebase.google.com/project/unitasky-4f9986dd/firestore). En **Reglas**, reemplazar las reglas completas con [firestore_rules_final.txt](./docs/firebase/firestore_rules_final.txt) y publicar. Las reglas incluyen el perfil y las tres subcolecciones. No es necesario publicar primero las de los avances 44, 45, 46 o 47.
3. Instalar el Avance 48 sobre el Avance 47 (o 46/45/44/43) en el mismo emulador y con la misma firma. No desinstalar ni borrar datos. La migración SQLite es automática. Si Android informa una firma incompatible, no desinstalar sin respaldar los datos.
4. Abrir UniTasky con la sesión existente o iniciar sesión con la misma cuenta. Entrar en Inicio o Mis tareas con conexión a Internet.
5. Abrir Firebase → Firestore → Datos → `usuarios/{uid}`. Deben aparecer automáticamente las subcolecciones `asignaturas`, `tareas` y `sesiones_enfoque` cuando se confirmen las escrituras de los registros existentes. No crearlas manualmente.
6. Crear, editar, completar y eliminar una tarea de prueba; verificar los cambios en el mismo documento. Probar también la eliminación de una asignatura de prueba con tareas asociadas, y la reconexión después de editar o eliminar una tarea sin Internet. Consultar [validación del Avance 45](./docs/firebase/validacion_avance45.md).
7. Iniciar, pausar, reanudar y guardar una sesión de enfoque de prueba. Confirmar el historial local y abrir `sesiones_enfoque` en Firestore; comparar fecha, segundos y referencia de tarea. Repetir sin Internet, reconectar y comprobar que aparece un solo documento. Eliminar la tarea de prueba y comprobar la eliminación de sus sesiones remotas. Consultar [validación del Avance 46](./docs/validacion_avance46.md).

Las reglas incluidas no se publican automáticamente. El primer inicio de sesión o un nuevo inicio de sesión con Firebase sigue requiriendo conexión. La comprobación real de Firestore y la compilación Android están pendientes de ejecutar en Android Studio.

## Requisitos

- Android 10 o superior (`minSdk 29`).
- `compileSdk 35`.
- `targetSdk 35`.
- Java 17.
- Android Studio con soporte para SDK 35, AGP 8.7.3 y Gradle Wrapper 8.9.
- Conexión a Internet para descargar dependencias, autenticarse por primera vez y sincronizar con Firebase.

## Estructura del proyecto

```text
UniTasky_Avance48/
├── app/                   Código Java, XML, Manifest y configuración Firebase
├── docs/                  Informe, capturas, diagramas, auditorías y reglas
├── gradle/wrapper/        Gradle Wrapper 8.9
├── .gitignore
├── build.gradle
├── gradle.properties
├── gradlew / gradlew.bat
├── README.md
└── settings.gradle
```

## Instalación y ejecución

1. Clonar o descargar el repositorio.
2. Abrir el proyecto en Android Studio.
3. Esperar la sincronización de Gradle.
4. Seleccionar un emulador o dispositivo con Android 10 o superior.
5. Ejecutar el módulo `app`.

## Base de datos

UniTasky utiliza SQLite para guardar la información de forma local. La organización principal es:

```text
UniTaskyContract → DatabaseHelper → SQLite
```

Las tablas utilizadas son:

- `usuarios`
- `asignaturas`
- `tareas`
- `sesiones_enfoque`

La base de datos utiliza `VERSION_BD = 8`. La versión 5 agregó `firebase_uid` a `usuarios`; la versión 6 añadió `sync_id` a `asignaturas` y `asignaturas_sync_pendiente`. La versión 7 añade `sync_id` a `tareas` y `tareas_sync_pendiente`. La versión 8 añade `sync_id` a `sesiones_enfoque` y la cola `sesiones_enfoque_sync_pendiente`. Las migraciones conservan los IDs, relaciones, tareas, sesiones, usuarios y operaciones anteriores. Las tres colas son metadatos de sincronización; no sustituyen las cuatro tablas académicas.

## Seguridad y buenas prácticas

El proyecto utiliza medidas básicas de seguridad acordes al alcance académico. Las consultas SQLite utilizan parámetros con `selectionArgs` y las inserciones o actualizaciones trabajan con `ContentValues`. Los `Cursor` se cierran después de usarlos.

Las Activities internas se mantienen con `android:exported="false"`, `allowBackup="false"` está configurado en el Manifest y las pantallas de Login y Registro utilizan `FLAG_SECURE`. El almacenamiento local conserva el hash SHA-256 heredado sin sal (limitación de seguridad, no recomendado para producción); `SharedPreferences` conserva el estado e ID local de sesión. Firebase Authentication valida la identidad y no se envían hashes ni contraseñas a Firestore.

`FileProvider` no se utiliza porque actualmente UniTasky no usa cámara ni comparte archivos mediante URI.

## Capturas del funcionamiento

Estas capturas se conservan de los avances anteriores; ilustran el diseño y funcionamiento histórico, no constituyen pruebas nuevas del Avance 48.

### Pantalla inicial

![Pantalla inicial de UniTasky](./docs/capturas/01_pantalla_inicial.png)

### Login

![Login de UniTasky](./docs/capturas/02_login.png)

### Dashboard al iniciar

![Dashboard inicial](./docs/capturas/03_dashboard_inicial.png)

### Dashboard con información registrada

![Dashboard con información registrada](./docs/capturas/03_dashboard.png)

### Agregar tarea

![Agregar tarea](./docs/capturas/04_agregar_tarea.png)

### Mis tareas

![Mis tareas](./docs/capturas/05_mis_tareas.png)

### Mis asignaturas

![Mis asignaturas](./docs/capturas/06_mis_asignaturas.png)

### Próximas entregas

![Próximas entregas](./docs/capturas/07_proximas_entregas.png)

### Modo Enfoque pausado

![Modo Enfoque pausado](./docs/capturas/08_modo_enfoque_pausado.png)

### Modo Enfoque activo

![Modo Enfoque activo](./docs/capturas/09_modo_enfoque_activo.png)

### Historial de enfoque

![Historial de enfoque](./docs/capturas/10_historial_enfoque.png)

### Cerrar sesión

![Cerrar sesión](./docs/capturas/11_cerrar_sesion.png)

## Diagrama de Navegación y Flujo de Pantallas

El siguiente diagrama muestra las principales Activities de UniTasky y cómo se relacionan mediante la navegación de la aplicación.

![Diagrama de Navegación de UniTasky](<./docs/diagramas/Diagrama de Navegación y Flujo Unitasky.png>)

## Modelo Entidad-Relación de SQLite

El modelo histórico representa las tablas académicas locales `usuarios`, `asignaturas`, `tareas` y `sesiones_enfoque`. No representa los metadatos de sincronización agregados posteriormente ni las subcolecciones Firestore.

![Modelo Entidad-Relación de UniTasky](<./docs/diagramas/Diagrama Modelo Entidad-Relación Unitasky.png>)

## Documentación en código

Las clases y métodos principales mantienen comentarios JavaDoc con etiquetas como `@param`, `@return` y `@throws` cuando corresponde. También se mantiene la clase `UniTaskyContract` para centralizar los nombres de tablas y columnas utilizados por SQLite.

## Informe de documentación técnica

El informe final del proyecto se encuentra dentro de la carpeta `docs`:

[Ver Informe de Documentación Técnica de UniTasky](./docs/Informe_Unitasky.docx)
