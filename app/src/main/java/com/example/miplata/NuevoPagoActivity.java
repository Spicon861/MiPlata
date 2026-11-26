package com.example.miplata;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.datepicker.MaterialDatePicker;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Formulario de un pago programado. Con paraEditar() se abre con los datos de
 * un pago existente y al guardar lo reemplaza.
 */
public class NuevoPagoActivity extends AppCompatActivity {

    private static final String EXTRA_ID = "id";
    private static final String EXTRA_NOMBRE = "nombre";
    private static final String EXTRA_MONTO = "monto";
    private static final String EXTRA_CATEGORIA = "categoria";
    private static final String EXTRA_CUENTA = "cuenta";
    private static final String EXTRA_VENCE = "vence";
    private static final String EXTRA_FRECUENCIA = "frecuencia";
    private static final String EXTRA_ULTIMO_PAGO = "ultimoPago";
    private static final String PREF_NOTIFICACIONES_PREGUNTADAS = "notificaciones_preguntadas";

    static Intent paraEditar(Context context, Pago p) {
        Intent intent = new Intent(context, NuevoPagoActivity.class)
                .putExtra(EXTRA_ID, p.id)
                .putExtra(EXTRA_NOMBRE, p.nombre)
                .putExtra(EXTRA_MONTO, p.monto)
                .putExtra(EXTRA_CATEGORIA, p.categoria)
                .putExtra(EXTRA_CUENTA, p.cuenta)
                .putExtra(EXTRA_VENCE, p.vence)
                .putExtra(EXTRA_FRECUENCIA, p.frecuencia);
        if (p.ultimoPago != null) intent.putExtra(EXTRA_ULTIMO_PAGO, (long) p.ultimoPago);
        return intent;
    }

    private EditText etAmount, etNombre;
    private Spinner spinnerCategoria, spinnerCuenta;
    private TextView tvFecha;
    private List<Categorias.Categoria> categorias;
    private List<String> cuentas;

    private String editandoId;
    private Long ultimoPago;
    private long vence;
    private String frecuencia = Pago.MENSUAL;

    // Las notificaciones de vencimiento necesitan permiso (Android 13+). Se piden al guardar el primer pago.
    private final ActivityResultLauncher<String> pedirNotificaciones = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), concedido -> finish());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Sesion.requerir(this)) return;
        setContentView(R.layout.activity_nuevo_pago);

        etAmount = findViewById(R.id.etAmount);
        etNombre = findViewById(R.id.etNombre);
        spinnerCategoria = findViewById(R.id.spinnerCategoria);
        spinnerCuenta = findViewById(R.id.spinnerCuenta);
        tvFecha = findViewById(R.id.tvFecha);
        ((TextView) findViewById(R.id.tvCurrencySymbol)).setText(Moneda.simbolo());

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        findViewById(R.id.filaFecha).setOnClickListener(v -> elegirFecha());
        findViewById(R.id.btnGuardar).setOnClickListener(v -> guardar());
        Navegacion.alPulsarListo(etNombre, this::guardar);

        Intent datos = getIntent();
        editandoId = datos.getStringExtra(EXTRA_ID);
        if (editandoId != null) {
            ((TextView) findViewById(R.id.tvToolbarTitle)).setText("Editar pago");
            ((TextView) findViewById(R.id.tvBtnGuardar)).setText("Guardar cambios");
            etNombre.setText(datos.getStringExtra(EXTRA_NOMBRE));
            etAmount.setText(String.valueOf(datos.getLongExtra(EXTRA_MONTO, 0)));
            vence = datos.getLongExtra(EXTRA_VENCE, System.currentTimeMillis());
            frecuencia = datos.getStringExtra(EXTRA_FRECUENCIA);
            if (datos.hasExtra(EXTRA_ULTIMO_PAGO)) ultimoPago = datos.getLongExtra(EXTRA_ULTIMO_PAGO, 0);
        } else {
            vence = Fechas.inicioDia(System.currentTimeMillis());
        }

        setupFrecuencia();
        setupCategorias(datos.getStringExtra(EXTRA_CATEGORIA));
        setupCuentas(datos.getStringExtra(EXTRA_CUENTA));
        mostrarFecha();
    }

    private void setupFrecuencia() {
        int seleccion = Math.max(0, Arrays.asList(Pago.FRECUENCIAS).indexOf(frecuencia));
        Navegacion.crearChips(findViewById(R.id.chipsFrecuencia), Pago.NOMBRES_FRECUENCIA, seleccion,
                posicion -> frecuencia = Pago.FRECUENCIAS[posicion]);
    }

    /** Categorías de gasto (incluye las creadas por el usuario); por defecto Hogar & Serv. */
    private void setupCategorias(String inicial) {
        categorias = Categorias.de(true);
        List<String> nombres = new ArrayList<>();
        for (Categorias.Categoria c : categorias) nombres.add(c.nombre);
        if (inicial != null && !nombres.contains(inicial)) {
            categorias.add(Categorias.buscar(inicial));
            nombres.add(inicial);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.item_spinner, nombres);
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        spinnerCategoria.setAdapter(adapter);
        spinnerCategoria.setSelection(Math.max(0, nombres.indexOf(inicial != null ? inicial : "Hogar & Serv.")));
        spinnerCategoria.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                ((ImageView) findViewById(R.id.ivCategoria)).setImageResource(categorias.get(position).icono);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void setupCuentas(String inicial) {
        cuentas = new ArrayList<>(Arrays.asList(getResources().getStringArray(R.array.cuentas_gasto)));
        if (inicial != null && !inicial.isEmpty() && !cuentas.contains(inicial)) cuentas.add(0, inicial);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.item_spinner, cuentas);
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        spinnerCuenta.setAdapter(adapter);
        if (inicial != null) spinnerCuenta.setSelection(Math.max(0, cuentas.indexOf(inicial)));
    }

    private void elegirFecha() {
        Calendar local = Fechas.ahora();
        local.setTimeInMillis(vence);
        // El calendario de Material trabaja en UTC: se le pasa el mismo día a medianoche UTC
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));

        MaterialDatePicker<Long> calendario = MaterialDatePicker.Builder.datePicker()
                .setTitleText("¿Cuándo vence?")
                .setSelection(utc.getTimeInMillis())
                .build();
        calendario.addOnPositiveButtonClickListener(dia -> {
            Calendar elegido = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            elegido.setTimeInMillis(dia);
            local.set(elegido.get(Calendar.YEAR), elegido.get(Calendar.MONTH), elegido.get(Calendar.DAY_OF_MONTH));
            vence = Fechas.inicioDia(local.getTimeInMillis());
            mostrarFecha();
        });
        calendario.show(getSupportFragmentManager(), "calendario");
    }

    private void mostrarFecha() {
        tvFecha.setText(Fechas.diaCompleto(vence));
    }

    private void guardar() {
        String nombre = etNombre.getText().toString().trim();
        String texto = etAmount.getText().toString();
        if (texto.isEmpty() || Long.parseLong(texto) == 0) {
            etAmount.setError("Ingresa el monto");
            etAmount.requestFocus();
            return;
        }
        if (nombre.isEmpty()) {
            etNombre.setError("Escribe qué vas a pagar");
            etNombre.requestFocus();
            return;
        }

        Pago p = new Pago(nombre, Long.parseLong(texto),
                categorias.get(spinnerCategoria.getSelectedItemPosition()).nombre,
                cuentas.isEmpty() ? "" : cuentas.get(spinnerCuenta.getSelectedItemPosition()),
                vence, frecuencia, false, ultimoPago);
        p.id = editandoId;
        // Deshabilitado: un segundo toque no crea el pago dos veces
        findViewById(R.id.btnGuardar).setEnabled(false);
        Datos.guardarPago(p);
        Toast.makeText(this, editandoId == null ? "Pago programado" : "Cambios guardados",
                Toast.LENGTH_SHORT).show();

        // La primera vez se piden las notificaciones; después se cierra el formulario
        boolean sinPermiso = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;
        boolean yaPreguntado = getPreferences(MODE_PRIVATE).getBoolean(PREF_NOTIFICACIONES_PREGUNTADAS, false);
        if (sinPermiso && !yaPreguntado) {
            getPreferences(MODE_PRIVATE).edit().putBoolean(PREF_NOTIFICACIONES_PREGUNTADAS, true).apply();
            pedirNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            finish();
        }
    }
}
