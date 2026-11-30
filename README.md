# UniTasky

UniTasky es una aplicación Android que desarrollé para organizar tareas y actividades académicas de una forma simple. La idea es tener en un solo lugar las asignaturas, fechas de entrega, prioridades, estados y sesiones de enfoque.

## Ficha del proyecto

- **Aplicación:** UniTasky
- **Alumno:** Denzel Álvarez
- **Asignatura:** Programación Android
- **Docente:** Leopoldo Rodríguez
- **Desarrollo:** Android nativo con Java y XML
- **Persistencia:** SQLite local + perfil y asignaturas en Cloud Firestore
- **Versión mínima:** Android 10 (`minSdk 29`)

## ¿Qué problema resuelve?

Durante el semestre se pueden acumular tareas de distintas asignaturas y no siempre es fácil recordar qué falta, qué fecha tiene cada entrega o qué actividades ya fueron completadas. UniTasky permite guardar y consultar esta información desde el teléfono y también registrar sesiones de enfoque asociadas a una tarea.

## Funcionalidades principales

- Registro e inicio de sesión mediante Firebase Authentication.
- Sesión interna vinculada con Firebase UID y `usuario_id` local.
- Dashboard con resumen académico.
- Crear, editar, eliminar y completar tareas.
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
- Cloud Firestore (perfil básico y asignaturas)
- RecyclerView
- CardView
- ConstraintLayout
- SharedPreferences
- ExecutorService
- Sensor de proximidad


## Firebase Authentication, UID y Cloud Firestore

El Avance 44 conserva el registro, inicio de sesión, recuperación de contraseña y vínculo entre Firebase UID y usuario local del Avance 43. SQLite sigue siendo la fuente principal de los datos académicos. Firestore almacena el perfil básico y una copia de las asignaturas de cada usuario.

```text
Firebase Authentication
        ↓
firebase_uid
        ├── SQLite → usuario_id local → tareas / asignaturas / sesiones
        └── Firestore → usuarios/{firebase_uid} → perfil básico
                                └── asignaturas/{asignatura_id}
```

El documento de perfil conserva `uid`, `nombre`, `correo`, `fecha_creacion` y `ultima_actualizacion`. No se guardan contraseñas, hashes ni tokens en Firestore. Cada documento de asignatura contiene los campos reales de SQLite: `id`, `nombre` y `usuario_id`. El ID del documento es un identificador estable `sync_id` (32 caracteres hexadecimales) generado una vez por registro. Se conserva al editar y evita que los IDs numéricos locales de distintos dispositivos sobrescriban otras asignaturas. El `usuario_id` de la asignatura es informativo; el propietario en la nube lo determina exclusivamente el UID de la ruta.

### Avance 44: sincronización de asignaturas

- `AsignaturaSyncStore` prepara una cola SQLite persistente y guarda los cambios de cada asignatura mediante triggers en la misma transacción que el CRUD local.
- `AsignaturaFirestoreHelper` envía lotes de hasta 50 operaciones mediante las API asíncronas de Firestore, sin esperar en la interfaz. Las consultas y confirmaciones SQLite se ejecutan en un `ScheduledExecutorService` de la aplicación; el repositorio conserva su `ExecutorService` original.
- La primera migración incorpora las asignaturas existentes a la cola. Al entrar a Inicio o Mis asignaturas, y después de registrar, editar o eliminar una asignatura, se solicita la sincronización.
- La cola contiene la última operación por documento, incluyendo las eliminaciones. Solo se borra una operación tras confirmación de Firestore y si su revisión todavía coincide; una edición o eliminación posterior permanece pendiente.
- Sin Internet, SQLite sigue funcionando con una sesión previamente autenticada. Los mensajes de CRUD confirman únicamente el guardado local. Firestore reintenta las escrituras pendientes cuando recupera la conexión; ante un error devuelto por Firebase se programa un reintento de 30 segundos mientras la sesión correspondiente siga activa. Volver a Inicio o Mis asignaturas también permite reintentar.
- Cada lote comprueba la asociación entre el usuario local y el UID de Firebase. Las reglas de la nube impiden que un usuario acceda a los documentos de otro.
- La sincronización es unidireccional (SQLite → Firestore). No descarga ni restaura registros desde otro dispositivo, no combina copias independientes y no continúa necesariamente si se fuerza el cierre de la app. No se borran los datos de SQLite cuando falla Firebase.
- Las tareas y sesiones de enfoque siguen exclusivamente en SQLite. Al eliminar una asignatura, las tareas que estaban asociadas quedan sin asignatura, como en el Avance 43.

### Configuración y prueba en Firebase

1. Reutilizar el proyecto `unitasky-4f9986dd`, el archivo `app/google-services.json`, Firebase Authentication y la base `(default)` que ya están configurados. No crear otro proyecto ni otra cuenta.
2. Abrir [Firestore de UniTasky](https://console.firebase.google.com/project/unitasky-4f9986dd/firestore). En **Reglas**, reemplazar las reglas por el contenido completo de [firestore_rules_avance44.txt](./docs/firebase/firestore_rules_avance44.txt) y publicar. Se conservan los permisos del perfil y se habilita el CRUD de asignaturas exclusivamente para su propietario.
3. Instalar el Avance 44 sobre el Avance 43 en el mismo emulador y con la misma firma de instalación. No desinstalar ni borrar los datos. La migración de SQLite es automática. Si Android informa una firma incompatible, no desinstalar sin respaldar los datos locales.
4. Abrir UniTasky con la sesión existente o iniciar sesión con la misma cuenta. Entrar a Mis asignaturas; esperar a que haya conexión y se confirme la subida.
5. En Firebase → Firestore → Datos, abrir `usuarios/{uid}/asignaturas`. Las asignaturas ya registradas deberían aparecer con sus campos, sin crear documentos manualmente.
6. Registrar una asignatura de prueba, editar su nombre y eliminarla. Verificar que se crea un único documento, que se modifica el mismo ID y que desaparece al eliminar. Comprobar también las operaciones sin conexión (ver [pruebas del Avance 44](./docs/firebase/validacion_avance44.md)).

La configuración de reglas se realiza en Firebase Console; el archivo incluido no publica las reglas automáticamente. La sesión inicial o un nuevo inicio de sesión con Firebase requiere conexión, igual que antes.

## Requisitos

- Android 10 o superior (`minSdk 29`).
- `compileSdk 35`.
- `targetSdk 35`.
- Java 17.
- Android Studio con soporte para SDK 35.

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

La base de datos utiliza `VERSION_BD = 6`. La versión 5 agregó `firebase_uid` a `usuarios`; la versión 6 añade `sync_id` a `asignaturas` y la tabla técnica `asignaturas_sync_pendiente`. La migración conserva los IDs, relaciones, tareas, sesiones y usuarios existentes. La cola es solo metadato interno de sincronización; no sustituye las cuatro tablas académicas.

## Seguridad y buenas prácticas

El proyecto utiliza medidas básicas de seguridad acordes al alcance académico. Las consultas SQLite utilizan parámetros con `selectionArgs` y las inserciones o actualizaciones trabajan con `ContentValues`. Los `Cursor` se cierran después de usarlos.

Las Activities internas se mantienen con `android:exported="false"`, `allowBackup="false"` está configurado en el Manifest y las pantallas de Login y Registro utilizan `FLAG_SECURE`. Las contraseñas se almacenan mediante hash y `SharedPreferences` conserva solamente la información mínima necesaria para la sesión.

`FileProvider` no se utiliza porque actualmente UniTasky no usa cámara ni comparte archivos mediante URI.

## Capturas del funcionamiento

Estas capturas corresponden al funcionamiento real de UniTasky durante las pruebas del proyecto.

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

El modelo representa las tablas `usuarios`, `asignaturas`, `tareas` y `sesiones_enfoque`, junto con las relaciones utilizadas por la aplicación.

![Modelo Entidad-Relación de UniTasky](<./docs/diagramas/Diagrama Modelo Entidad-Relación Unitasky.png>)

## Documentación en código

Las clases y métodos principales mantienen comentarios JavaDoc con etiquetas como `@param`, `@return` y `@throws` cuando corresponde. También se mantiene la clase `UniTaskyContract` para centralizar los nombres de tablas y columnas utilizados por SQLite.

## Informe de documentación técnica

El informe final del proyecto se encuentra dentro de la carpeta `docs`:

[Ver Informe de Documentación Técnica de UniTasky](./docs/Informe_Unitasky.docx)
