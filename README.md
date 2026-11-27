# UniTasky

UniTasky es una aplicación Android que desarrollé para organizar tareas y actividades académicas de una forma simple. La idea es tener en un solo lugar las asignaturas, fechas de entrega, prioridades, estados y sesiones de enfoque.

## Ficha del proyecto

- **Aplicación:** UniTasky
- **Alumno:** Denzel Álvarez
- **Asignatura:** Programación Android
- **Docente:** Leopoldo Rodríguez
- **Desarrollo:** Android nativo con Java y XML
- **Persistencia:** SQLite local
- **Versión mínima:** Android 10 (`minSdk 29`)

## ¿Qué problema resuelve?

Durante el semestre se pueden acumular tareas de distintas asignaturas y no siempre es fácil recordar qué falta, qué fecha tiene cada entrega o qué actividades ya fueron completadas. UniTasky permite guardar y consultar esta información desde el teléfono y también registrar sesiones de enfoque asociadas a una tarea.

## Funcionalidades principales

- Registro e inicio de sesión.
- Sesión de usuario guardada localmente.
- Dashboard con resumen académico.
- Crear, editar, eliminar y completar tareas.
- Búsqueda, filtros y orden de tareas.
- Gestión de asignaturas.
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
- RecyclerView
- CardView
- SharedPreferences
- ExecutorService
- Sensor de proximidad


## Firebase Authentication y vinculación local mediante UID

Desde el Avance 40, UniTasky mantiene Firebase Authentication para el Registro y el Login, pero ahora cada cuenta Firebase puede asociarse de forma estable con su perfil local mediante `firebase_uid`. SQLite continúa siendo la persistencia local principal y `usuario_id` sigue siendo el identificador utilizado internamente por tareas, asignaturas y sesiones de enfoque.

El vínculo actual es:

```text
Firebase Authentication
        ↓
firebase_uid
        ↓
usuario SQLite
        ↓
usuario_id local
```

Los usuarios nuevos guardan su UID al registrarse. Para cuentas creadas en los Avances 38 o 39, la primera autenticación del Avance 40 intenta buscar primero por UID; si todavía no existe la asociación, utiliza el correo autenticado como compatibilidad, guarda el UID en SQLite y continúa con el mismo `usuario_id` local. No se crean perfiles duplicados automáticamente.

Al cerrar sesión se limpian tanto `SessionManager` como Firebase Authentication. El archivo real de configuración continúa en:

```text
app/google-services.json
```

Cloud Firestore y la sincronización en la nube todavía no están implementados. Este avance solo prepara una identificación estable entre Firebase y SQLite para futuras integraciones.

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

La base de datos mantiene `VERSION_BD = 5`. La versión 5 agrega `firebase_uid` como columna opcional en `usuarios`, conservando los datos de versiones anteriores mediante una migración controlada.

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

![Diagrama de Navegación de UniTasky](./docs/diagramas/UniTasky_Diagrama_Navegacion.png)

## Modelo Entidad-Relación de SQLite

El modelo representa las tablas `usuarios`, `asignaturas`, `tareas` y `sesiones_enfoque`, junto con las relaciones utilizadas por la aplicación.

![Modelo Entidad-Relación de UniTasky](./docs/diagramas/UniTasky_MER_SQLite.png)

## Documentación en código

Las clases y métodos principales mantienen comentarios JavaDoc con etiquetas como `@param`, `@return` y `@throws` cuando corresponde. También se mantiene la clase `UniTaskyContract` para centralizar los nombres de tablas y columnas utilizados por SQLite.

## Informe de documentación técnica

El informe final del proyecto se encuentra dentro de la carpeta `docs`:

[Ver Informe de Documentación Técnica de UniTasky](./docs/Informe_Unitasky.docx)
