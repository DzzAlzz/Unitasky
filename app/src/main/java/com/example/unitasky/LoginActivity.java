package com.example.unitasky;

import com.example.unitasky.model.Usuario;
import com.example.unitasky.repository.TareaRepository;
import com.example.unitasky.util.FirestoreProfileHelper;
import com.example.unitasky.util.SessionManager;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.util.Patterns;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Pantalla de autenticación de usuarios de UniTasky.
 * Firebase Authentication valida las credenciales y SQLite conserva
 * el identificador local utilizado por el resto de la aplicación.
 */
public class LoginActivity extends Activity {

    private EditText edtCorreo;
    private EditText edtPassword;
    private TextView txtMostrarPassword;
    private Button btnIniciarSesion;
    private boolean passwordVisible = false;
    private boolean autenticando = false;
    private TareaRepository tareaRepository;
    private SessionManager sessionManager;
    private FirebaseAuth firebaseAuth;
    private FirestoreProfileHelper firestoreProfileHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
        );
        setContentView(R.layout.activity_login);

        edtCorreo = findViewById(R.id.edtCorreoLogin);
        edtPassword = findViewById(R.id.edtPasswordLogin);
        btnIniciarSesion = findViewById(R.id.btnIniciarSesion);
        TextView txtOlvidePassword = findViewById(R.id.txtOlvidePassword);
        TextView txtIrRegistro = findViewById(R.id.txtIrRegistro);
        txtMostrarPassword = findViewById(R.id.txtMostrarPassword);

        tareaRepository = new TareaRepository(this);
        sessionManager = new SessionManager(this);
        firebaseAuth = FirebaseAuth.getInstance();
        firestoreProfileHelper = new FirestoreProfileHelper();

        btnIniciarSesion.setOnClickListener(v -> validarLogin());

        txtIrRegistro.setOnClickListener(v -> {
            if (!autenticando && btnIniciarSesion.isEnabled()) {
                startActivity(new Intent(LoginActivity.this, RegistroActivity.class));
            }
        });

        txtOlvidePassword.setOnClickListener(v ->
                Toast.makeText(LoginActivity.this,
                        R.string.toast_recuperacion,
                        Toast.LENGTH_SHORT).show());

        txtMostrarPassword.setOnClickListener(v -> cambiarVisibilidadPassword());

        validarSesionExistente();
    }

    /**
     * Conserva una sesión previa únicamente cuando existen tanto la sesión local
     * como un usuario autenticado en Firebase.
     */
    private void validarSesionExistente() {
        if (!sessionManager.haySesionIniciada()) {
            // Evita conservar una sesión Firebase aislada de la sesión local de UniTasky.
            if (firebaseAuth.getCurrentUser() != null) {
                firebaseAuth.signOut();
            }
            return;
        }

        if (firebaseAuth.getCurrentUser() == null) {
            sessionManager.cerrarSesion();
            return;
        }

        btnIniciarSesion.setEnabled(false);
        long usuarioId = sessionManager.getUsuarioId();

        String uid = firebaseAuth.getCurrentUser().getUid();
        tareaRepository.obtenerUsuarioPorFirebaseUidAsync(uid, usuario ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (usuario != null && usuario.getId() == usuarioId
                            && sessionManager.haySesionIniciada()
                            && sessionManager.getUsuarioId() == usuarioId
                            && esCuentaActual(uid)) {
                        abrirInicio();
                        return;
                    }

                    sessionManager.cerrarSesion();
                    firebaseAuth.signOut();
                    btnIniciarSesion.setEnabled(true);
                })
        );
    }

    private void validarLogin() {
        String correo = edtCorreo.getText().toString().trim();
        String password = edtPassword.getText().toString();

        edtCorreo.setError(null);
        edtPassword.setError(null);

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

        if (autenticando) {
            return;
        }

        autenticando = true;
        btnIniciarSesion.setEnabled(false);

        firebaseAuth.signInWithEmailAndPassword(correo, password)
                .addOnCompleteListener(task -> {
                    if (isFinishing() || isDestroyed()) {
                        if (task.isSuccessful()) {
                            firebaseAuth.signOut();
                        }
                        return;
                    }

                    if (!task.isSuccessful()) {
                        manejarErrorFirebase(correo, task.getException());
                        return;
                    }

                    FirebaseUser usuarioFirebase = firebaseAuth.getCurrentUser();
                    if (usuarioFirebase == null || usuarioFirebase.getUid() == null
                            || usuarioFirebase.getUid().trim().isEmpty()) {
                        firebaseAuth.signOut();
                        finalizarAutenticacion();
                        Toast.makeText(this, R.string.toast_error_login_firebase, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    String correoFirebase = usuarioFirebase.getEmail();
                    String correoParaVincular = correoFirebase == null || correoFirebase.trim().isEmpty()
                            ? correo
                            : correoFirebase.trim();

                    buscarUsuarioLocalPorUid(usuarioFirebase.getUid(), correoParaVincular, password);
                });
    }

    /**
     * El UID es el vínculo principal entre Firebase Authentication y SQLite.
     * Si todavía no existe asociación, se usa el correo una sola vez como fallback
     * para compatibilizar cuentas creadas en los Avances 38 y 39.
     */
    private void buscarUsuarioLocalPorUid(String firebaseUid, String correo, String password) {
        tareaRepository.obtenerUsuarioPorFirebaseUidAsync(firebaseUid, usuario ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        if (esCuentaActual(firebaseUid)) firebaseAuth.signOut();
                        return;
                    }

                    if (usuario != null) {
                        iniciarSesionLocal(usuario, firebaseUid);
                        return;
                    }

                    buscarUsuarioLocalPorCorreoParaVincular(firebaseUid, correo, password);
                })
        );
    }

    private void buscarUsuarioLocalPorCorreoParaVincular(String firebaseUid, String correo, String password) {
        // El correo Firebase no verificado no acredita la propiedad de una cuenta local antigua.
        tareaRepository.validarUsuarioAsync(correo, password, usuario ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        if (esCuentaActual(firebaseUid)) firebaseAuth.signOut();
                        return;
                    }

                    if (usuario == null) {
                        if (esCuentaActual(firebaseUid)) firebaseAuth.signOut();
                        finalizarAutenticacion();
                        edtCorreo.setError(getString(R.string.error_usuario_local_no_encontrado));
                        edtCorreo.requestFocus();
                        return;
                    }

                    if (!esCuentaActual(firebaseUid)) {
                        finalizarAutenticacion();
                        return;
                    }
                    vincularFirebaseUid(usuario, firebaseUid);
                })
        );
    }

    private void vincularFirebaseUid(Usuario usuario, String firebaseUid) {
        tareaRepository.actualizarFirebaseUidAsync(usuario.getId(), firebaseUid, actualizado ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        if (esCuentaActual(firebaseUid)) firebaseAuth.signOut();
                        return;
                    }

                    if (!Boolean.TRUE.equals(actualizado)) {
                        if (esCuentaActual(firebaseUid)) firebaseAuth.signOut();
                        finalizarAutenticacion();
                        Toast.makeText(this, R.string.toast_error_vincular_firebase, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    iniciarSesionLocal(usuario, firebaseUid);
                })
        );
    }

    private boolean esCuentaActual(String uid) {
        FirebaseUser actual = firebaseAuth.getCurrentUser();
        return actual != null && uid != null && uid.equals(actual.getUid());
    }

    private void iniciarSesionLocal(Usuario usuario, String uidEsperado) {
        FirebaseUser usuarioFirebase = firebaseAuth.getCurrentUser();
        if (usuarioFirebase == null || !esCuentaActual(uidEsperado)) {
            finalizarAutenticacion();
            Toast.makeText(this, R.string.toast_error_login_firebase, Toast.LENGTH_SHORT).show();
            return;
        }

        String correoFirebase = usuarioFirebase.getEmail();
        String correoPerfil = correoFirebase == null || correoFirebase.trim().isEmpty()
                ? usuario.getCorreo()
                : correoFirebase.trim();

        // Firestore es complementario en este avance: se comprueba o completa el perfil
        // sin convertir la nube en un requisito para abrir la sesión local.
        firestoreProfileHelper.asegurarPerfil(
                usuarioFirebase.getUid(),
                usuario.getNombre(),
                correoPerfil,
                (exitoso, creado) -> {
                    // Si falla, el próximo Login volverá a intentar completar el perfil.
                }
        );

        sessionManager.iniciarSesion(usuario);
        autenticando = false;
        Toast.makeText(this, R.string.toast_login_correcto, Toast.LENGTH_SHORT).show();
        abrirInicio();
    }

    private void manejarErrorFirebase(String correo, Exception exception) {
        if (exception instanceof FirebaseAuthInvalidUserException) {
            comprobarCuentaLocalSinFirebase(correo);
            return;
        }

        finalizarAutenticacion();

        if (exception instanceof FirebaseNetworkException) {
            Toast.makeText(this, R.string.toast_error_conexion_firebase, Toast.LENGTH_SHORT).show();
            return;
        }

        if (exception instanceof FirebaseTooManyRequestsException) {
            Toast.makeText(this, R.string.toast_demasiados_intentos_firebase, Toast.LENGTH_SHORT).show();
            return;
        }

        if (exception instanceof FirebaseAuthInvalidCredentialsException) {
            edtPassword.setError(getString(R.string.error_credenciales));
            edtPassword.setText("");
            edtPassword.requestFocus();
            return;
        }

        Toast.makeText(this, R.string.toast_error_login_firebase, Toast.LENGTH_SHORT).show();
    }

    /**
     * Permite informar de forma sencilla cuando una cuenta de avances anteriores
     * todavía existe solo en SQLite y aún no fue registrada en Firebase.
     */
    private void comprobarCuentaLocalSinFirebase(String correo) {
        tareaRepository.existeCorreoAsync(correo, existe ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    finalizarAutenticacion();

                    if (Boolean.TRUE.equals(existe)) {
                        edtCorreo.setError(getString(R.string.error_cuenta_local_sin_firebase));
                        edtCorreo.requestFocus();
                    } else {
                        edtPassword.setError(getString(R.string.error_credenciales));
                        edtPassword.setText("");
                        edtPassword.requestFocus();
                    }
                })
        );
    }

    private void finalizarAutenticacion() {
        autenticando = false;
        btnIniciarSesion.setEnabled(true);
    }

    private void abrirInicio() {
        Intent intent = new Intent(LoginActivity.this, InicioActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void cambiarVisibilidadPassword() {
        passwordVisible = !passwordVisible;

        if (passwordVisible) {
            edtPassword.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
            txtMostrarPassword.setText(R.string.ocultar_contrasena);
        } else {
            edtPassword.setTransformationMethod(PasswordTransformationMethod.getInstance());
            txtMostrarPassword.setText(R.string.mostrar_contrasena);
        }
        edtPassword.setSelection(edtPassword.getText().length());
    }

    @Override
    protected void onDestroy() {
        if (tareaRepository != null) {
            tareaRepository.cerrar();
        }
        super.onDestroy();
    }
}
