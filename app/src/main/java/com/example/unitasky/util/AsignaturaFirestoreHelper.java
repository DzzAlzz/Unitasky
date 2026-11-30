package com.example.unitasky.util;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.example.unitasky.database.AsignaturaSyncStore;
import com.example.unitasky.database.AsignaturaSyncStore.Pendiente;
import com.example.unitasky.database.DatabaseHelper;
import com.example.unitasky.database.TareaSyncStore;
import com.example.unitasky.database.SesionEnfoqueSyncStore;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Sube los cambios confirmados en SQLite a Firestore sin bloquear la interfaz.
 * La cola pertenece a la aplicación, no a una Activity, y sobrevive al cierre de la app.
 */
public final class AsignaturaFirestoreHelper {

    private static final String TAG = "AcademicoSync";
    private static AsignaturaFirestoreHelper instancia;
    private final DatabaseHelper databaseHelper;
    private final SessionManager sessionManager;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
    // Solo se acceden desde el executor: un lote activo por UID y un reintento por UID.
    private final Set<String> enCurso = new HashSet<>();
    private final Set<String> reintentoProgramado = new HashSet<>();
    private final Map<String, Integer> fallos = new HashMap<>();

    private AsignaturaFirestoreHelper(Context context) {
        Context appContext = context.getApplicationContext();
        databaseHelper = new DatabaseHelper(appContext);
        sessionManager = new SessionManager(appContext);
    }

    public static synchronized AsignaturaFirestoreHelper obtener(Context context) {
        if (instancia == null) {
            instancia = new AsignaturaFirestoreHelper(context);
        }
        return instancia;
    }

    /** Se solicita después de un CRUD local o al entrar en Inicio/Mis asignaturas. */
    public void sincronizar() {
        executor.execute(this::sincronizarSesionActual);
    }

    private String uidActual() {
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        return usuario == null ? null : usuario.getUid();
    }

    private boolean mismaSesion(String uid, long usuarioId) {
        return uid != null && usuarioId > 0 && sessionManager.haySesionIniciada()
                && sessionManager.getUsuarioId() == usuarioId && uid.equals(uidActual());
    }

    private void sincronizarSesionActual() {
        String uid = uidActual();
        long usuarioId = sessionManager.getUsuarioId();
        if (!mismaSesion(uid, usuarioId) || enCurso.contains(uid) || reintentoProgramado.contains(uid)) {
            return;
        }

        try {
            // Selección consistente por fases: altas de asignaturas, bajas de sesiones,
            // cambios de tareas, altas de sesiones y finalmente bajas de asignaturas.
            // Los registros dependientes se eliminan antes que sus padres.
            com.example.unitasky.model.Usuario propietario = databaseHelper.obtenerUsuarioPorFirebaseUid(uid);
            if (propietario == null || propietario.getId() != usuarioId || !mismaSesion(uid, usuarioId)) return;
            SQLiteDatabase db = databaseHelper.getWritableDatabase();
            List<Pendiente> asignaturas;
            List<TareaSyncStore.Pendiente> tareas = Collections.emptyList();
            List<SesionEnfoqueSyncStore.Pendiente> sesiones = Collections.emptyList();
            db.beginTransaction();
            try {
                asignaturas = AsignaturaSyncStore.obtenerPendientes(db, usuarioId, uid, false);
                if (asignaturas.isEmpty()) {
                    sesiones = SesionEnfoqueSyncStore.obtenerPendientes(db, usuarioId, uid, true);
                    if (sesiones.isEmpty()) {
                        tareas = TareaSyncStore.obtenerPendientes(db, usuarioId, uid);
                        if (tareas.isEmpty()) {
                            sesiones = SesionEnfoqueSyncStore.obtenerPendientes(db, usuarioId, uid, false);
                            if (sesiones.isEmpty()) {
                                asignaturas = AsignaturaSyncStore.obtenerPendientes(db, usuarioId, uid, true);
                            }
                        }
                    }
                }
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            if (!mismaSesion(uid, usuarioId)) return;
            if (asignaturas.isEmpty() && tareas.isEmpty() && sesiones.isEmpty()) {
                fallos.remove(uid);
                return;
            }
            final List<Pendiente> lote = asignaturas;
            final List<TareaSyncStore.Pendiente> loteTareas = tareas;
            final List<SesionEnfoqueSyncStore.Pendiente> loteSesiones = sesiones;
            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            DocumentReference perfil = firestore.collection("usuarios").document(uid);
            CollectionReference coleccion = perfil.collection("asignaturas");
            WriteBatch batch = firestore.batch();
            for (Pendiente pendiente : lote) {
                DocumentReference documento = coleccion.document(pendiente.syncId);
                if (pendiente.eliminada) {
                    batch.delete(documento);
                } else {
                    Map<String, Object> datos = new HashMap<>();
                    datos.put("id", pendiente.id);
                    datos.put("nombre", pendiente.nombre);
                    datos.put("usuario_id", pendiente.usuarioId);
                    batch.set(documento, datos);
                }
            }
            TareaFirestoreHelper.agregarAlLote(batch, perfil.collection("tareas"), loteTareas);
            SesionEnfoqueFirestoreHelper.agregarAlLote(batch, perfil.collection("sesiones_enfoque"), loteSesiones);

            if (!mismaSesion(uid, usuarioId)) {
                return;
            }
            enCurso.add(uid);
            // Firestore mantiene escrituras pendientes sin conexión. Nunca esperamos en la UI.
            // La cola local no se limpia hasta recibir éxito del servidor.
            batch.commit().addOnCompleteListener(executor, resultado -> {
                enCurso.remove(uid);
                if (resultado.isSuccessful()) {
                    try {
                        if (!lote.isEmpty()) AsignaturaSyncStore.confirmar(databaseHelper.getWritableDatabase(), lote);
                        if (!loteTareas.isEmpty()) TareaSyncStore.confirmar(databaseHelper.getWritableDatabase(), loteTareas);
                        if (!loteSesiones.isEmpty()) SesionEnfoqueSyncStore.confirmar(databaseHelper.getWritableDatabase(), loteSesiones);
                        fallos.remove(uid);
                        // Si hubo cambios durante la subida, sus revisiones siguen en la cola.
                        sincronizarSesionActual();
                    } catch (RuntimeException e) {
                        Log.w(TAG, "No se pudo confirmar la cola local; se reintentará.");
                        programarReintento(uid, usuarioId);
                    }
                } else {
                    Log.w(TAG, "Sincronización académica pendiente; se reintentará.");
                    programarReintento(uid, usuarioId);
                }
            });
        } catch (RuntimeException e) {
            enCurso.remove(uid);
            Log.w(TAG, "No se pudo iniciar la sincronización académica.");
            programarReintento(uid, usuarioId);
        }
    }

    private void programarReintento(String uid, long usuarioId) {
        if (!mismaSesion(uid, usuarioId) || !reintentoProgramado.add(uid)) {
            return;
        }
        int intentos = Math.min(6, fallos.getOrDefault(uid, 0) + 1);
        fallos.put(uid, intentos);
        long espera = Math.min(900L, 30L << (intentos - 1));
        executor.schedule(() -> {
            reintentoProgramado.remove(uid);
            if (mismaSesion(uid, usuarioId)) {
                sincronizarSesionActual();
            }
        }, espera, TimeUnit.SECONDS);
    }
}
