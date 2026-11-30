package com.example.unitasky;

import com.example.unitasky.model.SesionEnfoque;
import com.example.unitasky.repository.TareaRepository;

import android.app.Activity;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/**
 * Pantalla que muestra el historial y tiempo acumulado de enfoque de una tarea.
 */
public class HistorialEnfoqueActivity extends Activity {

    public static final String EXTRA_TAREA_ID = "tarea_id";
    public static final String EXTRA_TAREA_TITULO = "tarea_titulo";

    private TareaRepository tareaRepository;
    private long tareaId;
    private TextView txtTarea;
    private TextView txtTiempoTotal;
    private TextView txtEstadoVacio;
    private LinearLayout contenedorSesiones;
    private boolean tareaValidada = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historial_enfoque);

        txtTarea = findViewById(R.id.txtHistorialTarea);
        txtTiempoTotal = findViewById(R.id.txtHistorialTiempoTotal);
        txtEstadoVacio = findViewById(R.id.txtHistorialVacio);
        contenedorSesiones = findViewById(R.id.contenedorSesionesEnfoque);
        Button btnVolver = findViewById(R.id.btnVolverHistorialEnfoque);

        tareaRepository = new TareaRepository(this);
        tareaId = getIntent().getLongExtra(EXTRA_TAREA_ID, 0);

        if (tareaId <= 0) {
            Toast.makeText(this, R.string.historial_enfoque_tarea_no_valida, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        btnVolver.setOnClickListener(v -> finish());

        tareaRepository.obtenerTareaPorIdAsync(tareaId, tarea ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    if (tarea == null) {
                        Toast.makeText(
                                this,
                                R.string.historial_enfoque_tarea_no_valida,
                                Toast.LENGTH_SHORT
                        ).show();
                        finish();
                        return;
                    }

                    String titulo = getIntent().getStringExtra(EXTRA_TAREA_TITULO);
                    if (titulo == null || titulo.trim().isEmpty()) {
                        titulo = tarea.getTitulo();
                    }
                    txtTarea.setText(getString(R.string.historial_enfoque_tarea_formato, titulo));
                    tareaValidada = true;
                    cargarSesiones();
                })
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tareaId > 0 && tareaRepository != null && tareaValidada) {
            cargarSesiones();
        }
    }

    private void cargarSesiones() {
        tareaRepository.sincronizarDatosAcademicos();
        tareaRepository.obtenerTiempoTotalEnfoqueAsync(tareaId, totalSegundos ->
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        txtTiempoTotal.setText(getString(
                                R.string.historial_enfoque_total_formato,
                                formatearDuracion(totalSegundos)
                        ));
                    }
                })
        );

        tareaRepository.obtenerSesionesEnfoqueAsync(tareaId, sesiones ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    contenedorSesiones.removeAllViews();

                    if (sesiones.isEmpty()) {
                        txtEstadoVacio.setVisibility(View.VISIBLE);
                        return;
                    }

                    txtEstadoVacio.setVisibility(View.GONE);
                    LayoutInflater inflater = LayoutInflater.from(this);

                    for (SesionEnfoque sesion : sesiones) {
                        View item = inflater.inflate(
                                R.layout.item_sesion_enfoque,
                                contenedorSesiones,
                                false
                        );
                        TextView txtFecha = item.findViewById(R.id.txtSesionFecha);
                        TextView txtDuracion = item.findViewById(R.id.txtSesionDuracion);

                        txtFecha.setText(sesion.getFecha());
                        txtDuracion.setText(getString(
                                R.string.historial_enfoque_duracion_formato,
                                formatearDuracion(sesion.getDuracionSegundos())
                        ));

                        contenedorSesiones.addView(item);
                    }
                })
        );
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

    @Override
    protected void onDestroy() {
        if (tareaRepository != null) {
            tareaRepository.cerrar();
        }
        super.onDestroy();
    }
}
