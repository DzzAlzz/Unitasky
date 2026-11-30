# Validación técnica — Avance 47

## Resultados comprobados en este entorno

- 31 archivos Java: parseo sintáctico con el compilador JDK 21 en modo Java 17 (`JavacTask.parse`), sin errores. Esto no resuelve tipos de Android/Firebase ni comprueba enlazado de recursos.
- 31 XML: parseo correcto. Imports internos revisados, excepto R generado por Android. Manifest: solo MainActivity exportada, allowBackup=false. Los archivos XML, Manifest, configuración Firebase, dependencias Gradle, temporizador y sensor permanecen byte a byte iguales a Avance 46.
- SQLite: se ejecutaron en SQLite de escritorio las sentencias SQL reales extraídas de los tres SyncStore, sobre una base de prueba con el esquema v5 y dos usuarios. Se simularon las migraciones 5→8, 6→8, 7→8 y la continuidad v8. Se comprobó conservación de filas e identificadores/colas anteriores, edición de estado, confirmación antigua que no elimina revisión nueva, desvinculación de tareas al eliminar asignatura, bajas de sesiones antes de tarea, persistencia de tombstones al reabrir y filtrado por UID incorrecto. No equivale a ejecutar SQLiteOpenHelper en Android.
- Reglas Firestore: revisión estática contra los campos enviados por los cuatro helpers. No se ejecutó el emulador ni se publicaron reglas.
- Se intentó `bash gradlew :app:assembleDebug --offline`. El wrapper no tenía Gradle 8.9 disponible y falló con `UnknownHostException: services.gradle.org`. ANDROID_HOME no está configurado. Gradle Sync y compilación Android quedan pendientes.
- Se conservan los archivos originales, incluidas capturas, diagramas y el informe. No hay cambio de esquema: VERSION_BD = 8.

## Pruebas que debe realizar el estudiante

1. Abrir Avance 47 en Android Studio, sincronizar Gradle y ejecutar Assemble Debug. Instalar sobre Avance 43–46 con la misma firma, sin borrar datos. Confirmar que los usuarios, asignaturas, tareas e historial se conservan.
2. En Firebase Console, publicar `docs/firebase/firestore_rules_avance47.txt`. No crear otro proyecto ni colecciones a mano.
3. Iniciar sesión con la cuenta actual; verificar perfil y las tres subcolecciones. Registrar otra cuenta de prueba, comprobar que se crea el perfil y que no queda bloqueado el registro si Firestore falla. Verificar cierre de sesión y acceso sin red solo con sesión previamente válida.
4. Crear, editar, completar y eliminar tareas; crear/editar asignatura y eliminarla conservando sus tareas desvinculadas. Registrar sesión de enfoque, pausar/reanudar, usar sensor, probar dispositivo sin sensor, consultar historial. Eliminar tarea de prueba y comprobar que desaparecen sus sesiones remotas.
5. Desactivar red, hacer CRUD y guardar una sesión, cerrar/reabrir app, reconectar; comprobar que la cola se vacía tras confirmaciones y que no reaparecen registros eliminados. Probar cambios rápidos durante un envío y respuesta antigua.
6. Con dos cuentas distintas, comprobar aislamiento local y en Firestore, incluyendo cerrar sesión/cambiar cuenta durante un lote pendiente. Con el simulador de reglas o emulador Firebase, comprobar rechazo de usuario no autenticado, UID ajeno, campos no permitidos y IDs inválidos, y permitir las escrituras legítimas. Revisar ausencia de credenciales en logs.
7. Revisar pantalla inicial, Registro, Login, Inicio, Mis tareas, Agregar/Editar tarea, Próximas entregas, Mis asignaturas, Agregar/Editar asignatura, Modo Enfoque e Historial. Comprobar rotación, regreso y cierre durante operaciones asíncronas. Documentar resultados reales antes del Avance 48.

Estado: revisión estática y pruebas de SQL completadas; compilación y pruebas Android/Firebase reales pendientes.
