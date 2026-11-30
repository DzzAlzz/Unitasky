package com.example.unitasky.database;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/** Cola SQLite persistente para los cambios de asignaturas (Avance 44). */
public final class AsignaturaSyncStore {

    private AsignaturaSyncStore() {}

    public static final String TABLA = "asignaturas_sync_pendiente";
    private static final int LIMITE_LOTE = 50;

    /**
     * Se ejecuta dentro de la creación/migración de SQLiteOpenHelper.
     * Los disparadores guardan el cambio y su operación de nube en la misma transacción.
     * No se eliminan filas académicas ni se modifican los IDs locales.
     */
    static void preparar(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE asignaturas ADD COLUMN sync_id TEXT");
        db.execSQL("UPDATE asignaturas SET sync_id = lower(hex(randomblob(16))) WHERE sync_id IS NULL");
        db.execSQL("CREATE UNIQUE INDEX asignaturas_sync_id_unico ON asignaturas(sync_id)");
        db.execSQL("CREATE TABLE asignaturas_sync_pendiente ("
                + "sync_id TEXT PRIMARY KEY NOT NULL, id INTEGER NOT NULL, "
                + "usuario_id INTEGER NOT NULL, nombre TEXT, "
                + "eliminada INTEGER NOT NULL CHECK(eliminada IN (0,1)), "
                + "revision TEXT NOT NULL)");
        db.execSQL("CREATE INDEX asignaturas_sync_usuario ON asignaturas_sync_pendiente(usuario_id)");

        // Los registros del Avance 43 quedan pendientes de su primera subida.
        db.execSQL("INSERT INTO asignaturas_sync_pendiente "
                + "(sync_id,id,usuario_id,nombre,eliminada,revision) "
                + "SELECT sync_id,id,usuario_id,nombre,0,lower(hex(randomblob(16))) "
                + "FROM asignaturas WHERE usuario_id IS NOT NULL AND usuario_id > 0");

        db.execSQL("CREATE TRIGGER asignaturas_sync_insert AFTER INSERT ON asignaturas "
                + "WHEN NEW.sync_id IS NOT NULL AND NEW.usuario_id > 0 BEGIN "
                + "INSERT OR REPLACE INTO asignaturas_sync_pendiente "
                + "(sync_id,id,usuario_id,nombre,eliminada,revision) VALUES "
                + "(NEW.sync_id,NEW.id,NEW.usuario_id,NEW.nombre,0,lower(hex(randomblob(16)))); END");
        db.execSQL("CREATE TRIGGER asignaturas_sync_update AFTER UPDATE OF nombre ON asignaturas "
                + "WHEN NEW.sync_id IS NOT NULL AND NEW.usuario_id > 0 BEGIN "
                + "INSERT OR REPLACE INTO asignaturas_sync_pendiente "
                + "(sync_id,id,usuario_id,nombre,eliminada,revision) VALUES "
                + "(NEW.sync_id,NEW.id,NEW.usuario_id,NEW.nombre,0,lower(hex(randomblob(16)))); END");
        db.execSQL("CREATE TRIGGER asignaturas_sync_delete AFTER DELETE ON asignaturas "
                + "WHEN OLD.sync_id IS NOT NULL AND OLD.usuario_id > 0 BEGIN "
                + "INSERT OR REPLACE INTO asignaturas_sync_pendiente "
                + "(sync_id,id,usuario_id,nombre,eliminada,revision) VALUES "
                + "(OLD.sync_id,OLD.id,OLD.usuario_id,NULL,1,lower(hex(randomblob(16)))); END");
    }

    /** Operación inmutable: la revisión impide borrar un cambio más nuevo al confirmar. */
    public static final class Pendiente {
        public final String syncId;
        public final long id;
        public final long usuarioId;
        public final String nombre;
        public final boolean eliminada;
        public final String revision;

        private Pendiente(Cursor cursor) {
            syncId = cursor.getString(0);
            id = cursor.getLong(1);
            usuarioId = cursor.getLong(2);
            nombre = cursor.getString(3);
            eliminada = cursor.getInt(4) == 1;
            revision = cursor.getString(5);
        }
    }

    /** Solo selecciona operaciones del usuario local vinculado al UID autenticado. */
    public static List<Pendiente> obtenerPendientes(SQLiteDatabase db, long usuarioId, String uid, boolean eliminadas) {
        List<Pendiente> pendientes = new ArrayList<>();
        if (usuarioId <= 0 || uid == null || uid.isEmpty()) {
            return pendientes;
        }
        try (Cursor cursor = db.rawQuery("SELECT p.sync_id,p.id,p.usuario_id,p.nombre,"
                + "p.eliminada,p.revision FROM asignaturas_sync_pendiente p "
                + "JOIN usuarios u ON u.id = p.usuario_id "
                + "WHERE p.usuario_id = ? AND u.firebase_uid = ? AND p.eliminada = ? "
                + "ORDER BY p.id LIMIT " + LIMITE_LOTE,
                new String[]{String.valueOf(usuarioId), uid, eliminadas ? "1" : "0"})) {
            while (cursor.moveToNext()) {
                pendientes.add(new Pendiente(cursor));
            }
        }
        return pendientes;
    }

    /** Se llama únicamente tras la confirmación remota del lote completo. */
    public static void confirmar(SQLiteDatabase db, List<Pendiente> lote) {
        db.beginTransaction();
        try {
            for (Pendiente pendiente : lote) {
                db.delete(TABLA, "sync_id = ? AND usuario_id = ? AND revision = ?",
                        new String[]{pendiente.syncId, String.valueOf(pendiente.usuarioId),
                                pendiente.revision});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
