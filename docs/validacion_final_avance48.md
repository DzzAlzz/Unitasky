# Validación final — UniTasky, Avance 48

## Comprobaciones ejecutadas en el entorno de preparación

| Prueba | Resultado |
|---|---|
| Sintaxis Java | 31 archivos analizados con JavacTask.parse (JDK 21, release 17): sin errores de sintaxis. No equivale a compilar contra Android/Firebase. |
| XML y referencias | 31 XML bien formados; referencias R de Java e imports internos cotejados con archivos y declaraciones de recursos. No sustituye AAPT/Gradle. |
| Manifest | 13 Activities declaradas y presentes en Java; MainActivity única exportada, allowBackup=false. |
| Configuración Firebase | JSON parseado; proyecto y package coinciden con unitasky-4f9986dd y com.example.unitasky. Archivo original conservado. |
| Gradle Wrapper | JAR íntegro; distribución 8.9; dependencias originales conservadas. |
| Migraciones 5→8, 6→8, 7→8 y continuidad 8 | Pruebas SQL locales satisfactorias en SQLite de escritorio. Se extrajeron las 26 sentencias SQL reales de los tres métodos preparar y se ejecutaron sobre un esquema v5 de prueba coherente con UniTaskyContract, dos usuarios y registros de cada entidad. |
| Colas | Se comprobó conservación de filas/colas previas, IDs estables, referencias de asignatura y tarea, cambio de estado, confirmación antigua que no elimina revisión nueva, selección con UID incorrecto sin resultados, desvinculación y bajas de sesiones/tareas, persistencia de bajas al cerrar/reabrir e integrity_check=ok. |
| Reglas | Revisión estática de campos enviados y rutas frente a las reglas del 47. Copia final idéntica. No se ejecutó Rules Simulator ni se publicaron reglas. |
| Conservación de código y recursos | Java, XML, app/build.gradle, Manifest, google-services.json, Gradle Wrapper y documentos originales conservados. |

Las pruebas SQL reproducen las operaciones relevantes a nivel de SQLite; no ejecutan el código Java de SQLiteOpenHelper ni las Activities en un dispositivo. No se emplearon datos reales de usuarios.

## Compilación

Se intentó `bash gradlew :app:assembleDebug --offline`. El wrapper intentó descargar Gradle 8.9 y falló con `java.net.UnknownHostException: services.gradle.org`. No hay SDK Android configurado mediante ANDROID_HOME. No se obtuvo BUILD SUCCESSFUL y no se generó APK. Gradle Sync y Assemble Debug deberán ejecutarse localmente.

## Pruebas pendientes en Android Studio y Firebase

1. Abrir el proyecto, Gradle Sync, Build/Assemble Debug; instalar sobre la versión existente con la misma firma sin desinstalar ni limpiar los datos. Comprobar migración y registros anteriores.
2. Publicar `docs/firebase/firestore_rules_final.txt`; iniciar sesión con cuenta existente; verificar UID, perfil, asignaturas, tareas y sesiones de enfoque en Firestore.
3. Verificar Main, Registro, Login, Inicio, Mis tareas, Agregar/Editar tarea, Próximas entregas, Mis asignaturas, Agregar/Editar asignatura, Modo Enfoque e Historial. Probar formularios, navegación y regreso, búsqueda/filtros, contador y fecha de próxima entrega.
4. Crear/editar/eliminar asignaturas y tareas de prueba, completar tarea y comprobar los cambios en el mismo documento. Eliminar asignatura y confirmar que sus tareas permanecen sin asociación. Eliminar tarea con sesiones y comprobar sus bajas remotas.
5. Iniciar enfoque sobre una tarea, probar pausa/reanudación, sensor y fallback, guardar y consultar historial. Probar giro de pantalla y salida durante el guardado. Comparar segundos y fecha con Firestore; verificar ausencia de duplicados.
6. Con sesión válida, desconectar red, hacer CRUD y guardar enfoque. Cerrar y reabrir sin borrar datos, reconectar, comprobar que se reflejen las operaciones y que las colas se vacíen tras confirmación. Probar cambios rápidos durante un envío.
7. Cerrar sesión, entrar con una segunda cuenta de prueba y comprobar aislamiento local y remoto; probar cambio de cuenta durante envío. En Rules Simulator/emulador probar rechazo de no autenticado, UID ajeno, campos extra e IDs inválidos, aceptación de operaciones legítimas y reintento idéntico de sesión. Revisar Logcat sin divulgar credenciales.
8. Registrar resultados reales y resolver cualquier fallo antes de la presentación. Ver checklist y guía de demostración.

**Estado:** cierre documental y verificación estática/SQL preparados; validación funcional Android/Firebase real pendiente.
