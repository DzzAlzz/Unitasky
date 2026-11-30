package com.example.unitasky;

import com.example.unitasky.repository.TareaRepository;
import com.example.unitasky.util.SessionManager;

import com.google.firebase.auth.FirebaseAuth;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

/**
 * Pantalla inicial que prepara la base de datos y dirige al Login o al Inicio según la sesión existente.
 */
public class MainActivity extends Activity {

    private TareaRepository tareaRepository;
    private SessionManager sessionManager;
    private Button btnComenzar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sessionManager = new SessionManager(this);
        tareaRepository = new TareaRepository(this);
        btnComenzar = findViewById(R.id.btnComenzar);

        btnComenzar.setEnabled(false);
        btnComenzar.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, LoginActivity.class))
        );

        // Abrir/migrar SQLite puede requerir trabajo de disco, por eso se hace fuera de la UI.
        boolean haySesion = sessionManager.haySesionIniciada();
        long usuarioId = sessionManager.getUsuarioId();
        FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();
        String firebaseUid = firebaseAuth.getCurrentUser() == null
                ? null
                : firebaseAuth.getCurrentUser().getUid();
        boolean haySesionFirebase = firebaseUid != null && !firebaseUid.trim().isEmpty();

        tareaRepository.prepararBaseDatosAsync(preparada -> {
            if (!haySesion || usuarioId <= 0 || !haySesionFirebase) {
                // La sesión de UniTasky solo se conserva cuando coinciden la sesión local
                // y la sesión autenticada por Firebase.
                if (haySesion && !haySesionFirebase) {
                    sessionManager.cerrarSesion();
                } else if (!haySesion && haySesionFirebase) {
                    firebaseAuth.signOut();
                }
                habilitarComenzar();
                return;
            }

            tareaRepository.obtenerUsuarioPorFirebaseUidAsync(
                    firebaseUid,
                    usuario -> runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (usuario != null && usuario.getId() == usuarioId
                                && sessionManager.haySesionIniciada()
                                && sessionManager.getUsuarioId() == usuarioId
                                && firebaseAuth.getCurrentUser() != null
                                && firebaseUid.equals(firebaseAuth.getCurrentUser().getUid())) {
                            abrirInicio();
                            return;
                        }

                        // Si las sesiones no corresponden al mismo usuario, se fuerza un Login limpio.
                        sessionManager.cerrarSesion();
                        firebaseAuth.signOut();
                        btnComenzar.setEnabled(true);
                    })
            );
        });
    }

    private void habilitarComenzar() {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) {
                btnComenzar.setEnabled(true);
            }
        });
    }

    private void abrirInicio() {
        Intent intent = new Intent(MainActivity.this, InicioActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        if (tareaRepository != null) {
            tareaRepository.cerrar();
        }
        super.onDestroy();
    }
}
