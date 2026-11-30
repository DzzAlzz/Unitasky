package com.example.unitasky.util;

import com.example.unitasky.database.SesionEnfoqueSyncStore.Pendiente;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.WriteBatch;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Traduce solo sesiones persistidas a escrituras Firestore, nunca eventos del temporizador. */
public final class SesionEnfoqueFirestoreHelper {
    private SesionEnfoqueFirestoreHelper() {}

    static void agregarAlLote(WriteBatch batch, CollectionReference coleccion, List<Pendiente> lote) {
        for (Pendiente p : lote) {
            DocumentReference doc = coleccion.document(p.syncId);
            if (p.eliminada) {
                batch.delete(doc);
            } else {
                Map<String, Object> datos = new HashMap<>();
                datos.put("id", p.id);
                datos.put("tarea_id", p.tareaId);
                datos.put("tarea_sync_id", p.tareaSyncId);
                datos.put("usuario_id", p.usuarioId);
                datos.put("fecha", p.fecha);
                datos.put("duracion_segundos", p.duracionSegundos);
                batch.set(doc, datos);
            }
        }
    }
}
