# Validación del Avance 44 — UniTasky

## Alcance

Base: UniTasky_Avance43.zip. Se añade únicamente la subida de asignaturas de SQLite a Firestore. No se descarga información académica de la nube. Se conserva el proyecto Firebase existente y la configuración del perfil.

## Pruebas en Android Studio y Firebase Console (pendientes de ejecución real)

Realizar primero Gradle Sync y Build → Make Project o `gradlew.bat :app:assembleDebug`. Publicar `firestore_rules_avance44.txt` en el proyecto existente. Instalar sin desinstalar la aplicación anterior, con la misma firma.

| Caso | Procedimiento | Resultado esperado |
|---|---|---|
| Migración 5 → 6 | Abrir Avance 44 sobre los datos del 43 | Usuarios, tareas, asignaturas y sesiones conservados; asignaturas existentes en Firestore tras confirmación |
| Alta | Crear una asignatura nueva desde Mis asignaturas | Registro local inmediato y un documento en la nube |
| Edición | Cambiar el nombre varias veces | Un único documento con el último nombre y el mismo ID de Firestore |
| Eliminación | Borrar una asignatura con una tarea asociada | Desaparece localmente y en la nube; tarea local conservada sin asignatura |
| Sin red | Con sesión iniciada, desactivar Internet, crear y editar una asignatura y borrar otra previamente sincronizada | CRUD local operativo, sin afirmar subida exitosa; cola conserva cambios |
| Reinicio sin red | Cerrar y volver a abrir manteniendo sesión y sin red | Datos y operaciones pendientes conservados |
| Reconexión | Restaurar Internet y entrar en Inicio/Mis asignaturas | Cambios llegan a Firestore, sin duplicados y sin recrear los registros eliminados |
| Cambio durante subida | Editar o eliminar mientras una operación previa está pendiente | La revisión anterior no elimina la operación más reciente de la cola |
| Fallo de permisos | En un proyecto de pruebas usar reglas que denieguen asignaturas y luego restaurar las reglas de este avance | Los datos locales se conservan; se reintenta tras restaurar permisos |
| Aislamiento | Crear segunda cuenta de prueba y consultar sus propias asignaturas | Los registros de la primera cuenta no aparecen en la segunda; las reglas rechazan acceso cruzado |
| Regresión | Registro, recuperación de contraseña, login, logout, tareas, dashboard, próximas entregas, modo enfoque, sensor e historial | Comportamiento del Avance 43 conservado |

No crear colecciones manualmente. Para verificar el estado de una asignatura local, usar App Inspection → Database Inspector. La tabla `asignaturas_sync_pendiente` conserva cambios no confirmados; tras sincronizar debería vaciarse para el usuario activo. No es una tabla para edición manual.

## Límites

El identificador `sync_id` es estable para la vida de una fila local. Una instalación limpia no recupera automáticamente las asignaturas en la nube ni deduplica registros creados de manera independiente en otros dispositivos. Las reglas protegen el acceso de clientes autenticados, no sustituyen una prueba de aislamiento con dos cuentas. No se garantiza envío en segundo plano cuando Android finaliza el proceso; las operaciones se reanudan al volver a abrir la app.

## Comprobaciones efectuadas al preparar el ZIP

- Analizador sintáctico Java (JDK, nivel Java 17): 27 archivos procesados sin errores sintácticos. No sustituye la resolución de dependencias ni una compilación Android completa.
- XML: 31 archivos correctamente analizados; los nombres de los recursos de texto permanecen intactos. Imports propios del proyecto comprobados.
- Pruebas con SQLite de escritorio usando el SQL real del esquema del Avance 43 y de la migración/cola del Avance 44: creación limpia, migración 5 → 6, conservación de usuarios/tareas/sesiones e IDs, carga inicial, altas, ediciones, eliminaciones, confirmaciones de revisiones antiguas, persistencia tras cerrar y abrir la base, rollback, aislamiento de consultas por UID e integridad de SQLite. Resultado: satisfactorio en estas pruebas locales simuladas.
- Comparación con el ZIP original: ningún archivo eliminado; `app/google-services.json`, Manifest, archivos Gradle de dependencias, configuración SDK y recursos de diseño intactos.
- Compilación Android: se intentó `./gradlew --offline :app:assembleDebug`, pero no está disponible la distribución Gradle 8.9 en el entorno y falló su descarga por falta de resolución DNS de `services.gradle.org`. No se obtuvo `BUILD SUCCESSFUL`.
- No se ejecutaron las reglas en el emulador de Firestore ni se conectó al proyecto Firebase real. Las pruebas funcionales de la tabla anterior siguen pendientes en Android Studio/Firebase Console.
