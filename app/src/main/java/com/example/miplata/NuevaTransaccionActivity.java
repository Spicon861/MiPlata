package com.example.miplata;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Formulario para registrar un gasto o ingreso. Con paraEditar() se abre con
 * los datos de un movimiento existente y al guardar lo reemplaza.
 */
public class NuevaTransaccionActivity extends AppCompatActivity {

    private static final String EXTRA_ID = "id";
    private static final String EXTRA_MONTO = "monto";
    private static final String EXTRA_CATEGORIA = "categoria";
    private static final String EXTRA_CUENTA = "cuenta";
    private static final String EXTRA_NOTA = "nota";
    private static final String EXTRA_FECHA = "fecha";
    private static final String EXTRA_LAT = "lat";
    private static final String EXTRA_LNG = "lng";
    private static final String EXTRA_LUGAR = "lugar";

    /** Abre el formulario con los datos de un movimiento para cambiarlos. */
    static Intent paraEditar(Context context, Movimiento m) {
        Intent intent = new Intent(context, NuevaTransaccionActivity.class)
                .putExtra(EXTRA_ID, m.id)
                .putExtra(EXTRA_MONTO, m.monto)
                .putExtra(EXTRA_CATEGORIA, m.categoria)
                .putExtra(EXTRA_CUENTA, m.cuenta)
                .putExtra(EXTRA_NOTA, m.nota)
                .putExtra(EXTRA_FECHA, m.fecha)
                .putExtra(EXTRA_LUGAR, m.lugar);
        if (m.tieneUbicacion()) {
            intent.putExtra(EXTRA_LAT, (double) m.lat).putExtra(EXTRA_LNG, (double) m.lng);
        }
        return intent;
    }

    private LinearLayout tabGasto, tabIngreso;
    private ImageView ivTabGasto, ivTabIngreso;
    private TextView tvTabGasto, tvTabIngreso, tvToolbarTitle, tvCurrencySymbol;
    private EditText etAmount, etNota;
    private Spinner spinnerCuenta;
    private GridLayout categoryGrid;

    private static final String TARJETA_NUEVA = "nueva";

    private boolean isGasto = true;
    private String currentCategory;

    /** id del movimiento que se está editando; null si es uno nuevo. */
    private String editandoId;
    /** Cuenta a seleccionar al llenar la lista de cuentas (la del movimiento editado). */
    private String cuentaInicial;

    // Fecha y hora del movimiento. Si el usuario no la cambia, se usa la hora de guardar.
    private long fecha = System.currentTimeMillis();
    private boolean fechaElegida = false;
    private TextView tvFechaHora;

    private Datos.Suscripcion suscripcion;
    private boolean enDemo = false;

    // Dónde ocurrió el movimiento (null = sin ubicación)
    private static final String PREF_UBICACION_PREGUNTADA = "ubicacion_preguntada";
    private TextView tvUbicacion;
    private ImageView ivUbicacion;
    private ImageButton btnQuitarUbicacion;
    private Double lat, lng;
    private String lugar = "";

    private final ActivityResultLauncher<String[]> pedirPermiso = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), resultado -> {
                if (Ubicacion.tienePermiso(this)) buscarUbicacion();
                else mostrarUbicacion("Agregar ubicación", false);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Sesion.requerir(this)) return;
        setContentView(R.layout.activity_nueva_transaccion);

        tvToolbarTitle = findViewById(R.id.tvToolbarTitle);
        tabGasto = findViewById(R.id.tabGasto);
        tabIngreso = findViewById(R.id.tabIngreso);
        ivTabGasto = findViewById(R.id.ivTabGasto);
        ivTabIngreso = findViewById(R.id.ivTabIngreso);
        tvTabGasto = findViewById(R.id.tvTabGasto);
        tvTabIngreso = findViewById(R.id.tvTabIngreso);
        tvCurrencySymbol = findViewById(R.id.tvCurrencySymbol);
        etAmount = findViewById(R.id.etAmount);
        etNota = findViewById(R.id.etNota);
        spinnerCuenta = findViewById(R.id.spinnerCuenta);
        categoryGrid = findViewById(R.id.categoryGrid);

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());

        tabGasto.setOnClickListener(v -> switchType(true));
        tabIngreso.setOnClickListener(v -> switchType(false));

        tvFechaHora = findViewById(R.id.tvFechaHora);
        findViewById(R.id.filaFecha).setOnClickListener(v -> elegirFecha());

        findViewById(R.id.btnAdjuntar).setOnClickListener(v ->
                Toast.makeText(this, "Disponible en una próxima versión", Toast.LENGTH_SHORT).show());

        findViewById(R.id.btnGuardar).setOnClickListener(v -> guardar());
        Navegacion.alPulsarListo(etNota, this::guardar);

        editandoId = getIntent().getStringExtra(EXTRA_ID);
        if (editandoId != null) {
            cargarParaEditar();
        } else {
            switchType(true);
            setupUbicacion(true);
        }
        mostrarFecha();
    }

    /** Llena el formulario con el movimiento que se va a editar. */
    private void cargarParaEditar() {
        Intent datos = getIntent();
        long monto = datos.getLongExtra(EXTRA_MONTO, 0);
        cuentaInicial = datos.getStringExtra(EXTRA_CUENTA);
        currentCategory = datos.getStringExtra(EXTRA_CATEGORIA);
        switchType(monto < 0);

        etAmount.setText(String.valueOf(Math.abs(monto)));
        etNota.setText(datos.getStringExtra(EXTRA_NOTA));
        fecha = datos.getLongExtra(EXTRA_FECHA, System.currentTimeMillis());
        fechaElegida = true;
        ((TextView) findViewById(R.id.tvBtnGuardar)).setText("Guardar cambios");

        // Se conserva la ubicación original; no se toma una nueva
        setupUbicacion(false);
        if (datos.hasExtra(EXTRA_LAT)) {
            lat = datos.getDoubleExtra(EXTRA_LAT, 0);
            lng = datos.getDoubleExtra(EXTRA_LNG, 0);
            String guardado = datos.getStringExtra(EXTRA_LUGAR);
            lugar = guardado == null ? "" : guardado;
            mostrarUbicacion(lugar.isEmpty() ? "Ubicación registrada" : lugar, true);
        }
    }

    /** Calendario para elegir el día y, después, reloj para la hora. */
    private void elegirFecha() {
        Calendar local = Calendar.getInstance();
        local.setTimeInMillis(fechaElegida ? fecha : System.currentTimeMillis());

        // El calendario de Material trabaja en UTC: se le pasa el mismo día a medianoche UTC
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));

        MaterialDatePicker<Long> calendario = MaterialDatePicker.Builder.datePicker()
                .setTitleText("¿Qué día fue?")
                .setSelection(utc.getTimeInMillis())
                .build();
        calendario.addOnPositiveButtonClickListener(dia -> {
            Calendar elegido = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            elegido.setTimeInMillis(dia);
            local.set(elegido.get(Calendar.YEAR), elegido.get(Calendar.MONTH),
                    elegido.get(Calendar.DAY_OF_MONTH));
            fecha = local.getTimeInMillis();
            fechaElegida = true;
            mostrarFecha();
            elegirHora();
        });
        calendario.show(getSupportFragmentManager(), "calendario");
    }

    private void elegirHora() {
        Calendar local = Calendar.getInstance();
        local.setTimeInMillis(fecha);
        MaterialTimePicker reloj = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(local.get(Calendar.HOUR_OF_DAY))
                .setMinute(local.get(Calendar.MINUTE))
                .setTitleText("¿A qué hora?")
                .build();
        reloj.addOnPositiveButtonClickListener(v -> {
            local.set(Calendar.HOUR_OF_DAY, reloj.getHour());
            local.set(Calendar.MINUTE, reloj.getMinute());
            local.set(Calendar.SECOND, 0);
            local.set(Calendar.MILLISECOND, 0);
            fecha = local.getTimeInMillis();
            mostrarFecha();
        });
        reloj.show(getSupportFragmentManager(), "reloj");
    }

    /** "Hoy, 1:52 p. m.", "Ayer, …" o "12 de octubre, …", y el aviso si la fecha es futura. */
    private void mostrarFecha() {
        long cuando = fechaElegida ? fecha : System.currentTimeMillis();
        tvFechaHora.setText(Fechas.tituloDia(cuando) + ", " + Fechas.hora12(cuando));
        boolean futura = fechaElegida && fecha > System.currentTimeMillis();
        findViewById(R.id.tvAvisoFuturo).setVisibility(futura ? View.VISIBLE : View.GONE);
    }

    /**
     * La ubicación se toma sola al abrir la pantalla, como la de una foto.
     * El permiso se pide automáticamente solo la primera vez; después el
     * usuario puede tocar la fila para agregarla.
     */
    private void setupUbicacion(boolean tomarAhora) {
        tvUbicacion = findViewById(R.id.tvUbicacion);
        ivUbicacion = findViewById(R.id.ivUbicacion);
        btnQuitarUbicacion = findViewById(R.id.btnQuitarUbicacion);

        btnQuitarUbicacion.setOnClickListener(v -> {
            lat = null;
            lng = null;
            lugar = "";
            mostrarUbicacion("Agregar ubicación", false);
        });
        findViewById(R.id.filaUbicacion).setOnClickListener(v -> {
            if (lat == null) agregarUbicacion();
        });

        if (!tomarAhora) {
            mostrarUbicacion("Agregar ubicación", false);
        } else if (Ubicacion.tienePermiso(this)) {
            buscarUbicacion();
        } else if (!getPreferences(MODE_PRIVATE).getBoolean(PREF_UBICACION_PREGUNTADA, false)) {
            agregarUbicacion();
        } else {
            mostrarUbicacion("Agregar ubicación", false);
        }
    }

    private void agregarUbicacion() {
        if (Ubicacion.tienePermiso(this)) {
            buscarUbicacion();
            return;
        }
        boolean yaPreguntada = getPreferences(MODE_PRIVATE).getBoolean(PREF_UBICACION_PREGUNTADA, false);
        boolean androidLaPuedePedir = shouldShowRequestPermissionRationale(Ubicacion.PERMISOS[0])
                || shouldShowRequestPermissionRationale(Ubicacion.PERMISOS[1]);
        if (yaPreguntada && !androidLaPuedePedir) {
            // El usuario la negó dos veces: Android ya no muestra el diálogo,
            // así que se abre la configuración de la app para activarla a mano.
            Toast.makeText(this, "Activa la ubicación en Permisos", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)));
            return;
        }
        getPreferences(MODE_PRIVATE).edit().putBoolean(PREF_UBICACION_PREGUNTADA, true).apply();
        pedirPermiso.launch(Ubicacion.PERMISOS);
    }

    private void buscarUbicacion() {
        mostrarUbicacion("Buscando ubicación…", false);
        Ubicacion.obtener(this, (nuevaLat, nuevaLng) -> {
            if (isFinishing()) return;
            if (nuevaLat == null) {
                mostrarUbicacion("No se pudo obtener la ubicación. Toca para reintentar", false);
                return;
            }
            lat = nuevaLat;
            lng = nuevaLng;
            mostrarUbicacion("Ubicación registrada", true);
            Ubicacion.nombrar(this, lat, lng, nombre -> {
                // Si mientras tanto el usuario la quitó, no se vuelve a mostrar
                if (isFinishing() || lat == null || nombre.isEmpty()) return;
                lugar = nombre;
                mostrarUbicacion(nombre, true);
            });
        });
    }

    private void mostrarUbicacion(String texto, boolean registrada) {
        tvUbicacion.setText(texto);
        tvUbicacion.setTextColor(getColor(registrada ? R.color.ink_primary : R.color.ink_secondary));
        ivUbicacion.setColorFilter(getColor(registrada ? R.color.brand_text : R.color.neutral_icon));
        btnQuitarUbicacion.setVisibility(registrada ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (Sesion.usuario() == null) return;
        suscripcion = Datos.escuchar(estado -> {
            enDemo = estado.demo;
            // Las categorías del usuario llegan (o cambian) con los datos: se redibuja la grilla
            renderCategories(Categorias.de(isGasto));
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (suscripcion != null) suscripcion.cancelar();
    }

    private void guardar() {
        String texto = etAmount.getText().toString();
        if (texto.isEmpty() || Long.parseLong(texto) == 0) {
            etAmount.setError("Ingresa un monto");
            etAmount.requestFocus();
            return;
        }
        long monto = Long.parseLong(texto) * (isGasto ? -1 : 1);
        Object cuenta = spinnerCuenta.getSelectedItem();
        Movimiento m = new Movimiento(monto, currentCategory,
                cuenta == null ? "" : cuenta.toString(),
                etNota.getText().toString().trim(),
                fechaElegida ? fecha : System.currentTimeMillis(),
                lat, lng, lugar);

        if (editandoId != null) {
            // Deshabilitado: un segundo toque no guarda el movimiento dos veces
            findViewById(R.id.btnGuardar).setEnabled(false);
            Datos.actualizarMovimiento(editandoId, m);
            Toast.makeText(this, "Cambios guardados", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // En la demo los movimientos no se guardan: primero hay que salir de ella
        if (enDemo) {
            Demo.preguntarSalir(this, () -> registrar(m));
        } else {
            registrar(m);
        }
    }

    private void registrar(Movimiento m) {
        // Deshabilitado: un segundo toque no guarda el movimiento dos veces
        findViewById(R.id.btnGuardar).setEnabled(false);
        Datos.guardarMovimiento(m);
        Toast.makeText(this, "Guardado: " + Moneda.conSigno(m.monto) + " en " + m.categoria,
                Toast.LENGTH_SHORT).show();
        finish();
    }

    private void switchType(boolean gasto) {
        isGasto = gasto;

        int colorSelected = getColor(gasto ? R.color.expense : R.color.income);
        int colorUnselected = getColor(R.color.ink_secondary);

        tabGasto.setBackgroundResource(gasto ? R.drawable.bg_segment_selected : 0);
        tabIngreso.setBackgroundResource(gasto ? 0 : R.drawable.bg_segment_selected);

        tvTabGasto.setTextColor(gasto ? colorSelected : colorUnselected);
        ivTabGasto.setColorFilter(gasto ? colorSelected : colorUnselected);
        tvTabIngreso.setTextColor(gasto ? colorUnselected : colorSelected);
        ivTabIngreso.setColorFilter(gasto ? colorUnselected : colorSelected);

        if (editandoId != null) tvToolbarTitle.setText(gasto ? "Editar gasto" : "Editar ingreso");
        else tvToolbarTitle.setText(gasto ? "Nuevo gasto" : "Nuevo ingreso");
        tvCurrencySymbol.setText((gasto ? "-" : "+") + Moneda.simbolo());
        tvCurrencySymbol.setTextColor(colorSelected);

        // Lista modificable: al editar, si la cuenta guardada ya no está en la lista se agrega
        List<String> cuentas = new ArrayList<>(Arrays.asList(getResources().getStringArray(
                gasto ? R.array.cuentas_gasto : R.array.cuentas_ingreso)));
        if (cuentaInicial != null && !cuentaInicial.isEmpty() && !cuentas.contains(cuentaInicial)) {
            cuentas.add(0, cuentaInicial);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.item_spinner, cuentas);
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        spinnerCuenta.setAdapter(adapter);
        if (cuentaInicial != null && cuentas.contains(cuentaInicial)) {
            spinnerCuenta.setSelection(cuentas.indexOf(cuentaInicial));
        }

        renderCategories(Categorias.de(gasto));
    }

    private void renderCategories(List<Categorias.Categoria> categorias) {
        categoryGrid.removeAllViews();
        // Se conserva la categoría elegida si existe para este tipo (al editar); si no, la primera
        String elegida = categorias.get(0).nombre;
        for (Categorias.Categoria c : categorias) {
            if (c.nombre.equals(currentCategory)) elegida = c.nombre;
        }
        LayoutInflater inflater = LayoutInflater.from(this);
        View tarjetaElegida = null;

        for (Categorias.Categoria categoria : categorias) {
            View card = inflater.inflate(R.layout.item_categoria, categoryGrid, false);
            ImageView icon = card.findViewById(R.id.ivIcono);
            TextView label = card.findViewById(R.id.tvNombre);
            icon.setImageResource(categoria.icono);
            label.setText(categoria.nombre);

            card.setOnClickListener(v -> selectCategory(card, categoria.nombre));
            // Las creadas por el usuario se eliminan manteniendo presionado
            if (categoria.id != null) {
                card.setOnLongClickListener(v -> {
                    eliminarCategoria(categoria);
                    return true;
                });
            }
            categoryGrid.addView(card);
            label.post(() -> ajustarPalabras(label));
            if (categoria.nombre.equals(elegida)) tarjetaElegida = card;
        }
        agregarTarjetaNueva(inflater);
        selectCategory(tarjetaElegida, elegida);
    }

    /** Última tarjeta de la grilla: "Nueva", para crear una categoría propia. */
    private void agregarTarjetaNueva(LayoutInflater inflater) {
        View card = inflater.inflate(R.layout.item_categoria, categoryGrid, false);
        card.setTag(TARJETA_NUEVA);
        ImageView icon = card.findViewById(R.id.ivIcono);
        icon.setImageResource(R.drawable.ic_add);
        icon.setBackgroundTintList(getColorStateList(R.color.brand_light));
        icon.setColorFilter(getColor(R.color.brand_text));
        TextView label = card.findViewById(R.id.tvNombre);
        label.setText("Nueva");
        label.setTextColor(getColor(R.color.brand_text));
        card.setContentDescription("Crear categoría");
        card.setOnClickListener(v -> crearCategoria());
        categoryGrid.addView(card);
    }

    private void crearCategoria() {
        // Las categorías se guardan en la cuenta: en la demo primero hay que salir
        if (enDemo) {
            Demo.preguntarSalir(this, this::crearCategoria);
            return;
        }
        NuevaCategoria.mostrar(this, isGasto, nombre -> {
            // Queda elegida cuando llegue de Firebase y se redibuje la grilla
            currentCategory = nombre;
        });
    }

    private void eliminarCategoria(Categorias.Categoria categoria) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("¿Eliminar \"" + categoria.nombre + "\"?")
                .setMessage("Ya no aparecerá para elegir. Los movimientos que ya tienen esta "
                        + "categoría no cambian.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (d, w) -> Datos.eliminarCategoria(categoria.id))
                .show();
    }

    /**
     * Reduce un poco la letra si una palabra no cabe en la tarjeta, para que
     * nunca se parta a la mitad ("Alimentació / n") cuando el teléfono usa letra grande.
     */
    private static void ajustarPalabras(TextView label) {
        float ancho = label.getWidth() - label.getPaddingLeft() - label.getPaddingRight();
        if (ancho <= 0) return;
        float minimo = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10,
                label.getResources().getDisplayMetrics());
        float tamano = label.getTextSize();
        while (tamano > minimo && palabraMasAncha(label, tamano) > ancho) {
            tamano -= 1f;
        }
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, tamano);
    }

    private static float palabraMasAncha(TextView label, float tamano) {
        TextPaint paint = new TextPaint(label.getPaint());
        paint.setTextSize(tamano);
        float max = 0;
        for (String palabra : label.getText().toString().split("\\s+")) {
            max = Math.max(max, paint.measureText(palabra));
        }
        return max;
    }

    private void selectCategory(View selectedCard, String nombre) {
        currentCategory = nombre;
        for (int i = 0; i < categoryGrid.getChildCount(); i++) {
            View child = categoryGrid.getChildAt(i);
            if (TARJETA_NUEVA.equals(child.getTag())) continue;
            boolean isSelected = child == selectedCard;
            child.setBackgroundResource(isSelected ? R.drawable.bg_card_selected : R.drawable.bg_card_white);
            ImageView icon = child.findViewById(R.id.ivIcono);
            // La categoría elegida toma el color del tipo: rojo si es gasto, verde si es ingreso
            int colorTipo = isGasto ? R.color.expense : R.color.income;
            icon.setBackgroundTintList(getColorStateList(
                    isSelected ? colorTipo : R.color.neutral_container));
            icon.setColorFilter(getColor(isSelected ? R.color.white : R.color.neutral_icon));
        }
    }
}
