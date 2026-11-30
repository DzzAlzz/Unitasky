package com.example.unitasky.util;

import android.content.Context;
import android.util.Log;

import com.example.unitasky.database.AsignaturaSyncStore;
import com.example.unitasky.database.AsignaturaSyncStore.Pendiente;
import com.example.unitasky.database.DatabaseHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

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

    private static final String TAG = "AsignaturaSync";
    private static AsignaturaFirestoreHelper instancia;
    private final DatabaseHelper databaseHelper;
    private final SessionManager sessionManager;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
    // Solo se acceden desde el executor: un lote activo por UID y un reintento por UID.
    private final Set<String> enCurso = new HashSet<>();
    private final Set<String> reintentoProgramado = new HashSet<>();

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
        if (!mismaSesion(uid, usuarioId) || enCurso.contains(uid)) {
            return;
        }

        try {
            List<Pendiente> lote = AsignaturaSyncStore.obtenerPendientes(
                    databaseHelper.getReadableDatabase(), usuarioId, uid);
            if (lote.isEmpty() || !mismaSesion(uid, usuarioId)) {
                return;
            }

            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            CollectionReference coleccion = firestore.collection("usuarios")
                    .document(uid).collection("asignaturas");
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
                        AsignaturaSyncStore.confirmar(databaseHelper.getWritableDatabase(), lote);
                        // Si hubo cambios durante la subida, sus revisiones siguen en la cola.
                        if (mismaSesion(uid, usuarioId)) {
                            sincronizarSesionActual();
                        }
                    } catch (RuntimeException e) {
                        Log.w(TAG, "No se pudo confirmar la cola local; se reintentará.");
                        programarReintento(uid, usuarioId);
                    }
                } else {
                    Log.w(TAG, "Sincronización de asignaturas pendiente; se reintentará.");
                    programarReintento(uid, usuarioId);
                }
            });
        } catch (RuntimeException e) {
            enCurso.remove(uid);
            Log.w(TAG, "No se pudo iniciar la sincronización de asignaturas.");
            programarReintento(uid, usuarioId);
        }
    }

    private void programarReintento(String uid, long usuarioId) {
        if (!mismaSesion(uid, usuarioId) || !reintentoProgramado.add(uid)) {
            return;
        }
        executor.schedule(() -> {
            reintentoProgramado.remove(uid);
            if (mismaSesion(uid, usuarioId)) {
                sincronizarSesionActual();
            }
        }, 30, TimeUnit.SECONDS);
    }
}
