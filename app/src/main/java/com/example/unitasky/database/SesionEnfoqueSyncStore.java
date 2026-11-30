package com.example.unitasky.database;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.List;

/** Cola de sesiones guardadas en SQLite. Las bajas se conservan aunque desaparezca la tarea. */
public final class SesionEnfoqueSyncStore {
    private SesionEnfoqueSyncStore() {}
    public static final String TABLA = "sesiones_enfoque_sync_pendiente";
    private static final String REVISION = "lower(hex(randomblob(16)))";
    private static final String COLUMNAS = "sync_id,id,tarea_id,tarea_sync_id,usuario_id,fecha,duracion_segundos,eliminada,revision";

    /** Migración no destructiva 7 a 8, después de preparar los IDs de tareas. */
    static void preparar(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE sesiones_enfoque ADD COLUMN sync_id TEXT");
        db.execSQL("UPDATE sesiones_enfoque SET sync_id=" + REVISION + " WHERE sync_id IS NULL");
        db.execSQL("CREATE UNIQUE INDEX sesiones_enfoque_sync_id_unico ON sesiones_enfoque(sync_id)");
        db.execSQL("CREATE TABLE sesiones_enfoque_sync_pendiente (sync_id TEXT PRIMARY KEY NOT NULL, id INTEGER NOT NULL, tarea_id INTEGER NOT NULL, tarea_sync_id TEXT NOT NULL, usuario_id INTEGER NOT NULL, fecha TEXT NOT NULL, duracion_segundos INTEGER NOT NULL, eliminada INTEGER NOT NULL CHECK(eliminada IN (0,1)), revision TEXT NOT NULL)");
        db.execSQL("CREATE INDEX sesiones_enfoque_sync_usuario ON sesiones_enfoque_sync_pendiente(usuario_id,eliminada)");
        // Solo las sesiones con una tarea y un propietario identificables se pueden subir.
        // Una fila histórica huérfana se conserva localmente, sin asignarle otro dueño.
        db.execSQL("INSERT INTO sesiones_enfoque_sync_pendiente (" + COLUMNAS + ") SELECT s.sync_id,s.id,s.tarea_id,t.sync_id,t.usuario_id,s.fecha,s.duracion_segundos,0," + REVISION
                + " FROM sesiones_enfoque s JOIN tareas t ON t.id=s.tarea_id WHERE t.usuario_id>0 AND t.sync_id IS NOT NULL AND s.duracion_segundos>0");
        db.execSQL("CREATE TRIGGER sesiones_enfoque_sync_insert AFTER INSERT ON sesiones_enfoque WHEN NEW.sync_id IS NOT NULL BEGIN "
                + "INSERT OR REPLACE INTO sesiones_enfoque_sync_pendiente (" + COLUMNAS + ") SELECT NEW.sync_id,NEW.id,NEW.tarea_id,t.sync_id,t.usuario_id,NEW.fecha,NEW.duracion_segundos,0," + REVISION
                + " FROM tareas t WHERE t.id=NEW.tarea_id AND t.usuario_id>0 AND t.sync_id IS NOT NULL AND NEW.duracion_segundos>0; END");
        // DatabaseHelper borra las sesiones antes que su tarea y dentro de la misma transacción.
        db.execSQL("CREATE TRIGGER sesiones_enfoque_sync_delete AFTER DELETE ON sesiones_enfoque WHEN OLD.sync_id IS NOT NULL BEGIN "
                + "INSERT OR REPLACE INTO sesiones_enfoque_sync_pendiente (" + COLUMNAS + ") SELECT OLD.sync_id,OLD.id,OLD.tarea_id,t.sync_id,t.usuario_id,OLD.fecha,OLD.duracion_segundos,1," + REVISION
                + " FROM tareas t WHERE t.id=OLD.tarea_id AND t.usuario_id>0 AND t.sync_id IS NOT NULL; END");
    }

    public static final class Pendiente {
        public final String syncId, tareaSyncId, fecha, revision;
        public final long id, tareaId, usuarioId;
        public final int duracionSegundos;
        public final boolean eliminada;

        private Pendiente(Cursor c) {
            syncId = c.getString(0);
            id = c.getLong(1);
            tareaId = c.getLong(2);
            tareaSyncId = c.getString(3);
            usuarioId = c.getLong(4);
            fecha = c.getString(5);
            duracionSegundos = c.getInt(6);
            eliminada = c.getInt(7) == 1;
            revision = c.getString(8);
        }
    }

    /** Los tombstones no dependen de que la tarea o sesión siga existiendo. */
    public static List<Pendiente> obtenerPendientes(SQLiteDatabase db, long usuarioId, String uid, boolean eliminadas) {
        List<Pendiente> lote = new ArrayList<>();
        if (usuarioId <= 0 || uid == null || uid.isEmpty()) return lote;
        try (Cursor c = db.rawQuery("SELECT p.sync_id,p.id,p.tarea_id,p.tarea_sync_id,p.usuario_id,p.fecha,p.duracion_segundos,p.eliminada,p.revision "
                + "FROM sesiones_enfoque_sync_pendiente p JOIN usuarios u ON u.id=p.usuario_id "
                + "WHERE p.usuario_id=? AND u.firebase_uid=? AND p.eliminada=? ORDER BY p.id LIMIT 50",
                new String[]{String.valueOf(usuarioId), uid, eliminadas ? "1" : "0"})) {
            while (c.moveToNext()) lote.add(new Pendiente(c));
        }
        return lote;
    }

    /** Solo se retira la revisión reconocida por Firestore. */
    public static void confirmar(SQLiteDatabase db, List<Pendiente> lote) {
        db.beginTransaction();
        try {
            for (Pendiente p : lote) {
                db.delete(TABLA, "sync_id=? AND usuario_id=? AND revision=?",
                        new String[]{p.syncId, String.valueOf(p.usuarioId), p.revision});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
