package com.example.unitasky.util;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

/**
 * Helper sencillo para crear o comprobar el perfil básico del usuario en Cloud Firestore.
 * Mantiene la lógica de Firestore separada de SQLite y no almacena información sensible.
 */
public class FirestoreProfileHelper {

    private static final String COLECCION_USUARIOS = "usuarios";
    private final FirebaseFirestore firestore;

    public FirestoreProfileHelper() {
        firestore = FirebaseFirestore.getInstance();
    }

    public interface PerfilCallback {
        void onResultado(boolean exitoso, boolean creado);
    }

    /**
     * Crea o reemplaza el perfil básico del usuario usando el UID como ID del documento.
     */
    public void crearPerfil(String uid, String nombre, String correo, PerfilCallback callback) {
        if (!datosValidos(uid, nombre, correo) || !esCuentaActual(uid)) {
            notificar(callback, false, false);
            return;
        }

        DocumentReference referencia = firestore
                .collection(COLECCION_USUARIOS)
                .document(uid);

        Map<String, Object> perfil = construirPerfil(uid, nombre, correo);
        referencia.set(perfil)
                .addOnSuccessListener(unused -> notificar(callback, true, true))
                .addOnFailureListener(e -> notificar(callback, false, false));
    }

    /**
     * Comprueba si existe usuarios/{uid}. Si falta, crea el perfil con los datos locales
     * disponibles; si Firestore no responde, informa el fallo sin modificar SQLite.
     */
    public void asegurarPerfil(String uid, String nombre, String correo, PerfilCallback callback) {
        if (!datosValidos(uid, nombre, correo) || !esCuentaActual(uid)) {
            notificar(callback, false, false);
            return;
        }

        DocumentReference referencia = firestore
                .collection(COLECCION_USUARIOS)
                .document(uid);

        referencia.get(Source.SERVER)
                .addOnSuccessListener(documento -> {
                    if (!esCuentaActual(uid)) {
                        notificar(callback, false, false);
                    } else if (documento.exists()) {
                        notificar(callback, true, false);
                    } else {
                        crearPerfil(uid, nombre, correo, callback);
                    }
                })
                .addOnFailureListener(e -> notificar(callback, false, false));
    }

    private Map<String, Object> construirPerfil(String uid, String nombre, String correo) {
        Map<String, Object> perfil = new HashMap<>();
        perfil.put("uid", uid);
        perfil.put("nombre", nombre);
        perfil.put("correo", correo);
        perfil.put("fecha_creacion", FieldValue.serverTimestamp());
        perfil.put("ultima_actualizacion", FieldValue.serverTimestamp());
        return perfil;
    }

    private boolean esCuentaActual(String uid) {
        FirebaseUser actual = FirebaseAuth.getInstance().getCurrentUser();
        return actual != null && uid.equals(actual.getUid());
    }

    private boolean datosValidos(String uid, String nombre, String correo) {
        return uid != null && !uid.trim().isEmpty()
                && nombre != null && !nombre.trim().isEmpty()
                && correo != null && !correo.trim().isEmpty();
    }

    private void notificar(PerfilCallback callback, boolean exitoso, boolean creado) {
        if (callback != null) {
            callback.onResultado(exitoso, creado);
        }
    }
}
