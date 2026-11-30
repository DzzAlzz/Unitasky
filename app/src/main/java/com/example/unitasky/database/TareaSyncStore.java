package com.example.unitasky.database;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.List;

/** Cola persistente de tareas; los triggers participan en la transacción del CRUD local. */
public final class TareaSyncStore {
    private TareaSyncStore() {}
    public static final String TABLA = "tareas_sync_pendiente";
    private static final String COLUMNAS = "sync_id,id,usuario_id,titulo,descripcion,tipo,fecha,prioridad,estado,asignatura_id,asignatura_sync_id,eliminada,revision";
    private static final String REVISION = "lower(hex(randomblob(16)))";
    private static final String REFERENCIA = "(SELECT a.sync_id FROM asignaturas a WHERE a.id=NEW.asignatura_id AND a.usuario_id=NEW.usuario_id)";
    private static final String VALORES = "NEW.sync_id,NEW.id,NEW.usuario_id,NEW.titulo,NEW.descripcion,NEW.tipo,NEW.fecha,NEW.prioridad,NEW.estado,NEW.asignatura_id," + REFERENCIA + ",0," + REVISION;

    /** Migración 6 a 7, también utilizada en instalaciones nuevas. */
    static void preparar(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE tareas ADD COLUMN sync_id TEXT");
        db.execSQL("UPDATE tareas SET sync_id=" + REVISION + " WHERE sync_id IS NULL");
        db.execSQL("CREATE UNIQUE INDEX tareas_sync_id_unico ON tareas(sync_id)");
        db.execSQL("CREATE TABLE tareas_sync_pendiente (sync_id TEXT PRIMARY KEY NOT NULL, id INTEGER NOT NULL, usuario_id INTEGER NOT NULL, titulo TEXT, descripcion TEXT, tipo TEXT, fecha TEXT, prioridad TEXT, estado TEXT, asignatura_id INTEGER, asignatura_sync_id TEXT, eliminada INTEGER NOT NULL CHECK(eliminada IN (0,1)), revision TEXT NOT NULL)");
        db.execSQL("CREATE INDEX tareas_sync_usuario ON tareas_sync_pendiente(usuario_id)");
        db.execSQL("INSERT INTO tareas_sync_pendiente (" + COLUMNAS + ") SELECT t.sync_id,t.id,t.usuario_id,t.titulo,t.descripcion,t.tipo,t.fecha,t.prioridad,t.estado,t.asignatura_id,a.sync_id,0," + REVISION
                + " FROM tareas t LEFT JOIN asignaturas a ON a.id=t.asignatura_id AND a.usuario_id=t.usuario_id WHERE t.usuario_id>0");
        db.execSQL("CREATE TRIGGER tareas_sync_insert AFTER INSERT ON tareas WHEN NEW.sync_id IS NOT NULL AND NEW.usuario_id>0 BEGIN INSERT OR REPLACE INTO tareas_sync_pendiente (" + COLUMNAS + ") VALUES (" + VALORES + "); END");
        db.execSQL("CREATE TRIGGER tareas_sync_update AFTER UPDATE OF titulo,descripcion,tipo,fecha,prioridad,estado,asignatura_id ON tareas WHEN NEW.sync_id IS NOT NULL AND NEW.usuario_id>0 BEGIN INSERT OR REPLACE INTO tareas_sync_pendiente (" + COLUMNAS + ") VALUES (" + VALORES + "); END");
        db.execSQL("CREATE TRIGGER tareas_sync_delete AFTER DELETE ON tareas WHEN OLD.sync_id IS NOT NULL AND OLD.usuario_id>0 BEGIN INSERT OR REPLACE INTO tareas_sync_pendiente (sync_id,id,usuario_id,eliminada,revision) VALUES (OLD.sync_id,OLD.id,OLD.usuario_id,1," + REVISION + "); END");
    }

    public static final class Pendiente {
        public final String syncId, titulo, descripcion, tipo, fecha, prioridad, estado, asignaturaSyncId, revision;
        public final long id, usuarioId;
        public final Long asignaturaId;
        public final boolean eliminada;
        private Pendiente(Cursor c) {
            syncId=c.getString(0); id=c.getLong(1); usuarioId=c.getLong(2);
            titulo=c.getString(3); descripcion=c.getString(4); tipo=c.getString(5);
            fecha=c.getString(6); prioridad=c.getString(7); estado=c.getString(8);
            asignaturaId=c.isNull(9) ? null : c.getLong(9);
            asignaturaSyncId=c.getString(10); eliminada=c.getInt(11)==1; revision=c.getString(12);
        }
    }

    public static List<Pendiente> obtenerPendientes(SQLiteDatabase db, long usuarioId, String uid) {
        List<Pendiente> lote = new ArrayList<>();
        if (usuarioId<=0 || uid==null || uid.isEmpty()) return lote;
        try (Cursor c=db.rawQuery("SELECT p.sync_id,p.id,p.usuario_id,p.titulo,p.descripcion,p.tipo,p.fecha,p.prioridad,p.estado,p.asignatura_id,p.asignatura_sync_id,p.eliminada,p.revision FROM tareas_sync_pendiente p JOIN usuarios u ON u.id=p.usuario_id WHERE p.usuario_id=? AND u.firebase_uid=? ORDER BY p.id LIMIT 50", new String[]{String.valueOf(usuarioId),uid})) {
            while (c.moveToNext()) lote.add(new Pendiente(c));
        }
        return lote;
    }

    /** Una confirmación antigua no puede borrar una edición o eliminación posterior. */
    public static void confirmar(SQLiteDatabase db, List<Pendiente> lote) {
        db.beginTransaction();
        try {
            for (Pendiente p:lote) db.delete(TABLA,"sync_id=? AND usuario_id=? AND revision=?",new String[]{p.syncId,String.valueOf(p.usuarioId),p.revision});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }
}
