# Checklist de entrega — UniTasky Avance 48

Marcar después de verificar personalmente cada punto.

## Instalación y configuración

- [ ] Abrir Avance 48 y completar Gradle Sync.
- [ ] Ejecutar Assemble Debug y comprobar BUILD SUCCESSFUL.
- [ ] Instalar sobre la versión anterior con misma firma; verificar conservación de registros, SQLite v8.
- [ ] Confirmar proyecto Firebase correcto y publicar `firebase/firestore_rules_final.txt`.
- [ ] Confirmar acceso a Firebase Console y emulador con conexión.

## Funciones académicas

- [ ] Registro, login y logout; UID vinculado; perfil en Firestore.
- [ ] Crear, editar y eliminar asignatura de prueba.
- [ ] Crear, editar, completar y eliminar tarea; comprobar dashboard, filtros y próximas entregas.
- [ ] Verificar que borrar una asignatura conserva las tareas sin asociación.
- [ ] Iniciar, pausar, reanudar y guardar enfoque; sensor y dispositivo sin sensor; historial.
- [ ] Verificar eliminación de sesiones al borrar su tarea.
- [ ] Comprobar navegación, regreso, rotación y cierre durante operaciones asíncronas.

## Sincronización y seguridad

- [ ] Ver perfil y las tres subcolecciones con sus documentos reales.
- [ ] Comprobar actualización del mismo documento, sin duplicados, y bajas remotas.
- [ ] Probar sin conexión con sesión válida, persistencia tras cerrar y reintento al reconectar.
- [ ] Probar dos cuentas y cambio de cuenta durante envío.
- [ ] Comprobar reglas: propietario permitido; UID ajeno/no autenticado rechazados; campos no permitidos rechazados.
- [ ] Revisar Logcat sin mostrar credenciales, hashes o tokens.

## Repositorio y presentación

- [ ] Revisar README, diagramas, capturas e informe (documentación histórica conservada).
- [ ] Subir avances 44–48 en sus ramas con los archivos correspondientes, no duplicar la versión final.
- [ ] Integrar Avance-48 en dev y main conservando el historial.
- [ ] Comparar contenido de las tres ramas y configurar main como predeterminada.
- [ ] Ensayar `GUIA_DEMOSTRACION_FIREBASE.md`; utilizar cuenta y registros de demostración.
- [ ] Evitar exponer contraseñas, hashes, tokens y datos personales ajenos.
