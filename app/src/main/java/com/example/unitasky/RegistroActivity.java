package com.example.unitasky;

import com.example.unitasky.repository.TareaRepository;
import com.example.unitasky.util.FirestoreProfileHelper;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Patterns;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Pantalla que permite registrar un nuevo usuario en la base de datos local.
 */
public class RegistroActivity extends Activity {

    private EditText edtNombre;
    private EditText edtCorreo;
    private EditText edtPassword;
    private EditText edtConfirmarPassword;
    private Button btnCrearCuenta;
    private TareaRepository tareaRepository;
    private FirebaseAuth firebaseAuth;
    private FirestoreProfileHelper firestoreProfileHelper;
    private boolean registrando = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
        );
        setContentView(R.layout.activity_registro);

        edtNombre = findViewById(R.id.edtNombreRegistro);
        edtCorreo = findViewById(R.id.edtCorreoRegistro);
        edtPassword = findViewById(R.id.edtPasswordRegistro);
        edtConfirmarPassword = findViewById(R.id.edtConfirmarPassword);
        btnCrearCuenta = findViewById(R.id.btnCrearCuenta);
        TextView txtVolverLogin = findViewById(R.id.txtVolverLogin);

        tareaRepository = new TareaRepository(this);
        firebaseAuth = FirebaseAuth.getInstance();
        firestoreProfileHelper = new FirestoreProfileHelper();

        btnCrearCuenta.setOnClickListener(v -> validarRegistro());
        txtVolverLogin.setOnClickListener(v -> finish());
    }

    private void validarRegistro() {
        String nombre = edtNombre.getText().toString().trim();
        String correo = edtCorreo.getText().toString().trim();
        String password = edtPassword.getText().toString();
        String confirmarPassword = edtConfirmarPassword.getText().toString();

        edtNombre.setError(null);
        edtCorreo.setError(null);
        edtPassword.setError(null);
        edtConfirmarPassword.setError(null);

        if (nombre.isEmpty()) {
            edtNombre.setError(getString(R.string.error_nombre_vacio));
            edtNombre.requestFocus();
            return;
        }

        if (correo.isEmpty()) {
            edtCorreo.setError(getString(R.string.error_correo_vacio));
            edtCorreo.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            edtCorreo.setError(getString(R.string.error_correo_invalido));
            edtCorreo.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            edtPassword.setError(getString(R.string.error_password_vacio));
            edtPassword.requestFocus();
            return;
        }

        if (password.length() < 6) {
            edtPassword.setError(getString(R.string.error_password_corta));
            edtPassword.requestFocus();
            return;
        }

        if (confirmarPassword.isEmpty()) {
            edtConfirmarPassword.setError(getString(R.string.error_confirmar_password));
            edtConfirmarPassword.requestFocus();
            return;
        }

        if (!password.equals(confirmarPassword)) {
            edtConfirmarPassword.setError(getString(R.string.error_password_distinta));
            edtConfirmarPassword.requestFocus();
            return;
        }

        if (registrando) {
            return;
        }
        registrando = true;
        btnCrearCuenta.setEnabled(false);

        tareaRepository.existeCorreoAsync(correo, existe ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (existe) {
                        registrando = false;
                        btnCrearCuenta.setEnabled(true);
                        edtCorreo.setError(getString(R.string.error_correo_registrado));
                        edtCorreo.requestFocus();
                        return;
                    }

                    registrarEnFirebase(nombre, correo, password);
                })
        );
    }

    /**
     * Crea primero la cuenta mediante Firebase Authentication. Si Firebase responde
     * correctamente, el usuario se guarda también en SQLite para conservar el
     * funcionamiento local de UniTasky.
     */
    private void registrarEnFirebase(String nombre, String correo, String password) {
        firebaseAuth.createUserWithEmailAndPassword(correo, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        finalizarRegistroConErrorFirebase(task.getException());
                        return;
                    }

                    FirebaseUser usuarioFirebase = task.getResult() != null
                            ? task.getResult().getUser()
                            : firebaseAuth.getCurrentUser();

                    if (usuarioFirebase == null || usuarioFirebase.getUid() == null
                            || usuarioFirebase.getUid().trim().isEmpty()) {
                        eliminarCuentaFirebaseTrasFalloLocal();
                        return;
                    }

                    insertarUsuarioLocal(nombre, correo, password, usuarioFirebase.getUid());
                });
    }

    private void insertarUsuarioLocal(String nombre, String correo, String password, String firebaseUid) {
        tareaRepository.insertarUsuarioAsync(nombre, correo, password, firebaseUid, idUsuario ->
                runOnUiThread(() -> {
                    if (idUsuario == null || idUsuario == -1L) {
                        eliminarCuentaFirebaseTrasFalloLocal();
                        return;
                    }

                    crearPerfilFirestore(nombre, correo, firebaseUid);
                })
        );
    }

    /**
     * Crea el perfil básico en usuarios/{uid}. Un fallo temporal de Firestore no
     * elimina una cuenta válida de Authentication ni el usuario ya guardado en SQLite.
     */
    private void crearPerfilFirestore(String nombre, String correo, String firebaseUid) {
        Handler handler = new Handler(Looper.getMainLooper());
        // Firestore puede mantener la escritura pendiente sin Internet; el registro local ya existe.
        Runnable limite = () -> finalizarPerfilRegistro(firebaseUid, false);
        handler.postDelayed(limite, 8000);
        firestoreProfileHelper.crearPerfil(firebaseUid, nombre, correo, (exitoso, creado) ->
                runOnUiThread(() -> {
                    handler.removeCallbacks(limite);
                    finalizarPerfilRegistro(firebaseUid, exitoso);
                })
        );
    }

    private void finalizarPerfilRegistro(String uid, boolean exitoso) {
        if (!registrando) return; // Ignora la respuesta tardía si ya venció el plazo.
        registrando = false;
        FirebaseUser actual = firebaseAuth.getCurrentUser();
        if (actual != null && uid.equals(actual.getUid())
                && !new com.example.unitasky.util.SessionManager(this).haySesionIniciada()) {
            firebaseAuth.signOut();
        }
        if (isFinishing() || isDestroyed()) return;
        btnCrearCuenta.setEnabled(true);
        int mensaje = exitoso ? R.string.toast_usuario_registrado_firestore
                : R.string.toast_usuario_registrado_firestore_pendiente;
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
        finish();
    }

    /**
     * Intenta eliminar la cuenta Firebase recién creada cuando SQLite no pudo
     * completar el registro local. Así se reduce la posibilidad de que ambos
     * sistemas queden desincronizados durante este avance.
     */
    private void eliminarCuentaFirebaseTrasFalloLocal() {
        FirebaseUser usuarioFirebase = firebaseAuth.getCurrentUser();

        if (usuarioFirebase == null) {
            firebaseAuth.signOut();
            mostrarErrorRegistroLocal();
            return;
        }

        usuarioFirebase.delete().addOnCompleteListener(task -> {
            firebaseAuth.signOut();
            mostrarErrorRegistroLocal();
        });
    }

    private void mostrarErrorRegistroLocal() {
        registrando = false;
        btnCrearCuenta.setEnabled(true);

        if (isFinishing() || isDestroyed()) {
            return;
        }

        Toast.makeText(
                this,
                R.string.toast_error_registrar_usuario,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void finalizarRegistroConErrorFirebase(Exception exception) {
        registrando = false;
        btnCrearCuenta.setEnabled(true);

        if (isFinishing() || isDestroyed()) {
            return;
        }

        if (exception instanceof FirebaseAuthUserCollisionException) {
            edtCorreo.setError(getString(R.string.error_correo_registrado_firebase));
            edtCorreo.requestFocus();
            return;
        }

        if (exception instanceof FirebaseAuthWeakPasswordException) {
            edtPassword.setError(getString(R.string.error_password_firebase));
            edtPassword.requestFocus();
            return;
        }

        if (exception instanceof FirebaseAuthInvalidCredentialsException) {
            edtCorreo.setError(getString(R.string.error_correo_invalido));
            edtCorreo.requestFocus();
            return;
        }

        int mensaje = exception instanceof FirebaseNetworkException
                ? R.string.toast_error_conexion_firebase
                : R.string.toast_error_registro_firebase;

        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        if (tareaRepository != null) {
            tareaRepository.cerrar();
        }
        super.onDestroy();
    }
}
