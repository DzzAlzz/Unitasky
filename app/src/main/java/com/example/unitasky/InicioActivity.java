package com.example.unitasky;

import com.example.unitasky.model.Usuario;
import com.example.unitasky.repository.TareaRepository;
import com.example.unitasky.util.SessionManager;

import com.google.firebase.auth.FirebaseAuth;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import java.util.Locale;

/**
 * Panel principal que resume la información académica y permite acceder a los módulos de UniTasky.
 */
public class InicioActivity extends Activity {

    private TextView txtUsuarioSesion;
    private TextView txtCantidadPendientes;
    private TextView txtCantidadCompletadas;
    private TextView txtCantidadAsignaturas;
    private TextView txtProximaTitulo;
    private TextView txtProximaAsignatura;
    private TextView txtProximaFecha;
    private TextView txtProximaPrioridad;
    private TextView txtTiempoTotalEnfoque;
    private TextView txtUltimaSesionTarea;
    private TextView txtUltimaSesionDetalle;
    private TareaRepository tareaRepository;
    private SessionManager sessionManager;
    private boolean validandoSesion = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inicio);

        sessionManager = new SessionManager(this);
        tareaRepository = new TareaRepository(this);

        txtUsuarioSesion = findViewById(R.id.txtUsuarioSesion);
        txtCantidadPendientes = findViewById(R.id.txtCantidadPendientes);
        txtCantidadCompletadas = findViewById(R.id.txtCantidadCompletadas);
        txtCantidadAsignaturas = findViewById(R.id.txtCantidadAsignaturas);
        txtProximaTitulo = findViewById(R.id.txtProximaTitulo);
        txtProximaAsignatura = findViewById(R.id.txtProximaAsignatura);
        txtProximaFecha = findViewById(R.id.txtProximaFecha);
        txtProximaPrioridad = findViewById(R.id.txtProximaPrioridad);
        txtTiempoTotalEnfoque = findViewById(R.id.txtTiempoTotalEnfoque);
        txtUltimaSesionTarea = findViewById(R.id.txtUltimaSesionTarea);
        txtUltimaSesionDetalle = findViewById(R.id.txtUltimaSesionDetalle);

        Button btnMisTareas = findViewById(R.id.btnMisTareas);
        Button btnAgregarTarea = findViewById(R.id.btnAgregarTarea);
        Button btnProximasEntregas = findViewById(R.id.btnProximasEntregas);
        Button btnMisAsignaturas = findViewById(R.id.btnMisAsignaturas);
        Button btnModoEnfoque = findViewById(R.id.btnModoEnfoque);
        Button btnCerrarSesion = findViewById(R.id.btnCerrarSesion);

        btnMisTareas.setOnClickListener(v ->
                startActivity(new Intent(InicioActivity.this, MisTareasActivity.class)));

        btnAgregarTarea.setOnClickListener(v ->
                startActivity(new Intent(InicioActivity.this, AgregarTareaActivity.class)));

        btnProximasEntregas.setOnClickListener(v ->
                startActivity(new Intent(InicioActivity.this, ProximasEntregasActivity.class)));

        btnMisAsignaturas.setOnClickListener(v ->
                startActivity(new Intent(InicioActivity.this, MisAsignaturasActivity.class)));

        btnModoEnfoque.setOnClickListener(v ->
                startActivity(new Intent(InicioActivity.this, ModoEnfoqueActivity.class)));

        btnCerrarSesion.setOnClickListener(v -> confirmarCierreSesion());
    }

    @Override
    protected void onResume() {
        super.onResume();
        validarSesionYCargar();
    }

    private void validarSesionYCargar() {
        if (sessionManager == null || tareaRepository == null || validandoSesion) {
            return;
        }

        FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();
        String firebaseUid = firebaseAuth.getCurrentUser() == null
                ? null
                : firebaseAuth.getCurrentUser().getUid();
        if (!sessionManager.haySesionIniciada()
                || firebaseUid == null
                || firebaseUid.trim().isEmpty()) {
            sessionManager.cerrarSesion();
            firebaseAuth.signOut();
            volverAlLogin();
            return;
        }

        validandoSesion = true;
        long usuarioId = sessionManager.getUsuarioId();

        // Verifica que la sesión Firebase y la sesión SQLite correspondan al mismo usuario.
        tareaRepository.obtenerUsuarioPorFirebaseUidAsync(firebaseUid, usuario ->
                runOnUiThread(() -> {
                    validandoSesion = false;

                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (usuario == null || usuario.getId() != usuarioId
                            || !sessionManager.haySesionIniciada()
                            || sessionManager.getUsuarioId() != usuarioId
                            || firebaseAuth.getCurrentUser() == null
                            || !firebaseUid.equals(firebaseAuth.getCurrentUser().getUid())) {
                        sessionManager.cerrarSesion();
                        firebaseAuth.signOut();
                        volverAlLogin();
                        return;
                    }

                    mostrarUsuarioActual(usuario);
                    cargarResumen();
                    tareaRepository.sincronizarDatosAcademicos();
                })
        );
    }

    private void mostrarUsuarioActual(Usuario usuario) {
        String nombre = usuario.getNombre() == null ? "" : usuario.getNombre().trim();
        String correo = usuario.getCorreo() == null ? "" : usuario.getCorreo().trim();

        if (!nombre.isEmpty()) {
            txtUsuarioSesion.setText(getString(R.string.formato_usuario_sesion_nombre, nombre, correo));
        } else {
            txtUsuarioSesion.setText(getString(R.string.formato_usuario_sesion, correo));
        }
    }

    private void cargarResumen() {
        tareaRepository.contarTareasPendientesAsync(cantidad ->
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        txtCantidadPendientes.setText(String.valueOf(cantidad));
                    }
                })
        );

        tareaRepository.contarTareasCompletadasAsync(cantidad ->
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        txtCantidadCompletadas.setText(String.valueOf(cantidad));
                    }
                })
        );

        tareaRepository.contarAsignaturasAsync(cantidad ->
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        txtCantidadAsignaturas.setText(String.valueOf(cantidad));
                    }
                })
        );

        tareaRepository.obtenerProximaEntregaAsync(proximaEntrega ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (proximaEntrega == null) {
                        txtProximaTitulo.setText(R.string.sin_entregas_inicio);
                        txtProximaAsignatura.setVisibility(View.GONE);
                        txtProximaFecha.setVisibility(View.GONE);
                        txtProximaPrioridad.setVisibility(View.GONE);
                    } else {
                        txtProximaTitulo.setText(proximaEntrega.getTitulo());
                        txtProximaAsignatura.setVisibility(View.VISIBLE);
                        txtProximaFecha.setVisibility(View.VISIBLE);
                        txtProximaPrioridad.setVisibility(View.VISIBLE);

                        String nombreAsignatura = proximaEntrega.getAsignaturaNombre() == null
                                || proximaEntrega.getAsignaturaNombre().trim().isEmpty()
                                ? getString(R.string.sin_asignatura)
                                : proximaEntrega.getAsignaturaNombre();

                        txtProximaAsignatura.setText(
                                getString(R.string.formato_asignatura, nombreAsignatura)
                        );
                        txtProximaFecha.setText(
                                getString(R.string.formato_fecha, proximaEntrega.getFecha())
                        );
                        txtProximaPrioridad.setText(
                                getString(R.string.formato_prioridad, proximaEntrega.getPrioridad())
                        );
                    }
                })
        );

        cargarResumenEnfoque();
    }

    private void cargarResumenEnfoque() {
        tareaRepository.obtenerTiempoTotalEnfoqueUsuarioAsync(totalSegundos ->
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        txtTiempoTotalEnfoque.setText(formatearDuracion(totalSegundos));
                    }
                })
        );

        tareaRepository.obtenerUltimaSesionEnfoqueUsuarioAsync(ultimaSesion -> {
            if (ultimaSesion == null) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    txtUltimaSesionTarea.setText(R.string.resumen_enfoque_sin_sesiones);
                    txtUltimaSesionDetalle.setVisibility(View.GONE);
                });
                return;
            }

            tareaRepository.obtenerTareaPorIdAsync(ultimaSesion.getTareaId(), tarea ->
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (tarea == null) {
                            txtUltimaSesionTarea.setText(R.string.resumen_enfoque_sin_sesiones);
                            txtUltimaSesionDetalle.setVisibility(View.GONE);
                            return;
                        }

                        txtUltimaSesionTarea.setText(tarea.getTitulo());
                        txtUltimaSesionDetalle.setVisibility(View.VISIBLE);
                        txtUltimaSesionDetalle.setText(getString(
                                R.string.resumen_enfoque_ultima_detalle,
                                ultimaSesion.getFecha(),
                                formatearDuracion(ultimaSesion.getDuracionSegundos())
                        ));
                    })
            );
        });
    }

    private String formatearDuracion(int totalSegundos) {
        int horas = totalSegundos / 3600;
        int minutos = (totalSegundos % 3600) / 60;
        int segundos = totalSegundos % 60;

        if (horas > 0) {
            return String.format(Locale.getDefault(), "%02d:%02d:%02d", horas, minutos, segundos);
        }
        return String.format(Locale.getDefault(), "%02d:%02d", minutos, segundos);
    }

    private void confirmarCierreSesion() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.cerrar_sesion)
                .setMessage(R.string.confirmar_cerrar_sesion)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.cerrar_sesion, (dialog, which) -> {
                    sessionManager.cerrarSesion();
                    FirebaseAuth.getInstance().signOut();
                    volverAlLogin();
                })
                .show();
    }

    private void volverAlLogin() {
        Intent intent = new Intent(InicioActivity.this, LoginActivity.class);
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
