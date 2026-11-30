package com.example.unitasky.util;

import com.example.unitasky.database.TareaSyncStore.Pendiente;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.WriteBatch;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Traduce las operaciones de tareas a escrituras Firestore. Usa el coordinador común. */
public final class TareaFirestoreHelper {
    private TareaFirestoreHelper() {}

    static void agregarAlLote(WriteBatch batch, CollectionReference coleccion, List<Pendiente> lote) {
        for (Pendiente p:lote) {
            DocumentReference doc=coleccion.document(p.syncId);
            if (p.eliminada) {
                batch.delete(doc);
            } else {
                Map<String,Object> datos=new HashMap<>();
                datos.put("id",p.id);
                datos.put("usuario_id",p.usuarioId);
                datos.put("titulo",p.titulo);
                datos.put("descripcion",p.descripcion);
                datos.put("tipo",p.tipo);
                datos.put("fecha",p.fecha);
                datos.put("prioridad",p.prioridad);
                datos.put("estado",p.estado);
                // El ID local solo es informativo; la referencia real es el ID estable.
                datos.put("asignatura_id",p.asignaturaSyncId==null ? null : p.asignaturaId);
                datos.put("asignatura_sync_id",p.asignaturaSyncId);
                batch.set(doc,datos);
            }
        }
    }
}
