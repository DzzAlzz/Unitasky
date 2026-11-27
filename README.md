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


## Firebase Authentication en Registro y Login

Desde el Avance 39, UniTasky utiliza Firebase Authentication de forma progresiva tanto para registrar cuentas como para validar el inicio de sesión mediante correo y contraseña. SQLite continúa siendo la persistencia local principal porque las tareas, asignaturas, sesiones de enfoque y el identificador local del usuario todavía dependen de la base de datos del dispositivo.

El flujo actual es:

```text
Registro → Firebase Authentication + SQLite
Login → Firebase Authentication + SQLite
```

Al registrar una cuenta, Firebase crea primero el usuario remoto y UniTasky guarda también el perfil local. Al iniciar sesión, Firebase valida las credenciales y después UniTasky busca el mismo correo en SQLite para recuperar el `usuario_id` utilizado por el resto de la aplicación. `SessionManager` continúa administrando la sesión local con ese identificador.

Al cerrar sesión se limpian tanto la sesión local como la sesión de Firebase. El archivo real de configuración continúa en:

```text
app/google-services.json
```

Cloud Firestore, sincronización en la nube y el uso de Firebase UID dentro de SQLite todavía no están implementados.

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

La base de datos mantiene `VERSION_BD = 4`.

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
