package com.example.miplata;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMapOptions;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

/**
 * Hoja inferior con el detalle de un movimiento (sheet_movimiento.xml):
 * todos sus datos, dónde ocurrió (con mapa de Google Maps) y los botones
 * Editar y Eliminar.
 */
final class DetalleMovimiento {

    private static final float ZOOM_CALLE = 16f;

    private DetalleMovimiento() {}

    static void mostrar(Context context, Movimiento m) {
        BottomSheetDialog hoja = new BottomSheetDialog(context);
        View v = LayoutInflater.from(context).inflate(R.layout.sheet_movimiento, null, false);

        mostrarEncabezado(v, m);
        mostrarDatos(v, m);
        MapView mapa = mostrarUbicacion(v, m);
        mostrarAcciones(v, m, hoja);

        hoja.setContentView(v);
        // Abre completa: el detalle es largo y así no queda cortado a la mitad
        hoja.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        hoja.getBehavior().setSkipCollapsed(true);
        if (mapa != null) {
            // El MapView necesita que le avisen del ciclo de vida de la hoja
            hoja.setOnShowListener(d -> {
                mapa.onStart();
                mapa.onResume();
            });
            hoja.setOnDismissListener(d -> {
                mapa.onPause();
                mapa.onStop();
                mapa.onDestroy();
            });
        }
        hoja.show();
    }

    private static void mostrarEncabezado(View v, Movimiento m) {
        Context context = v.getContext();
        ImageView ivIcono = v.findViewById(R.id.ivIcono);
        ivIcono.setImageResource(m.icono());
        ivIcono.setBackgroundTintList(context.getColorStateList(Moneda.color(m.monto)));

        ((TextView) v.findViewById(R.id.tvTitulo)).setText(m.titulo());
        // Si el título ya es la categoría (no hay nota), no se repite
        String tipo = m.esGasto() ? "Gasto" : "Ingreso";
        ((TextView) v.findViewById(R.id.tvSubtitulo)).setText(
                m.nota.isEmpty() ? tipo : m.categoria + " · " + tipo);

        TextView tvMonto = v.findViewById(R.id.tvMonto);
        tvMonto.setText(Moneda.conSigno(m.monto));
        tvMonto.setTextColor(context.getColor(Moneda.color(m.monto)));

        v.findViewById(R.id.tvProgramado).setVisibility(m.esProgramado() ? View.VISIBLE : View.GONE);
    }

    private static void mostrarDatos(View v, Movimiento m) {
        LinearLayout contenedor = v.findViewById(R.id.contenedorDatos);
        agregarDato(contenedor, "Tipo", m.esGasto() ? "Gasto" : "Ingreso");
        agregarDato(contenedor, "Categoría", m.categoria);
        agregarDato(contenedor, "Fecha", Fechas.diaCompleto(m.fecha));
        agregarDato(contenedor, "Hora", Fechas.hora12(m.fecha));
        agregarDato(contenedor, "Cuenta", m.cuenta.isEmpty() ? "Sin cuenta" : m.cuenta);
        agregarDato(contenedor, "Nota", m.nota.isEmpty() ? "Sin nota" : m.nota);
    }

    private static void agregarDato(LinearLayout contenedor, String etiqueta, String valor) {
        View fila = LayoutInflater.from(contenedor.getContext()).inflate(R.layout.item_dato, contenedor, false);
        ((TextView) fila.findViewById(R.id.tvEtiqueta)).setText(etiqueta);
        ((TextView) fila.findViewById(R.id.tvValor)).setText(valor);
        contenedor.addView(fila);
    }

    /** Editar abre el formulario con los datos; Eliminar pide confirmación. */
    private static void mostrarAcciones(View v, Movimiento m, BottomSheetDialog hoja) {
        Context context = v.getContext();
        // Los de la demo no existen en Firebase (no tienen id): no se pueden tocar
        boolean editable = m.id != null;
        v.findViewById(R.id.accionesMovimiento).setVisibility(editable ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.tvAvisoDemo).setVisibility(editable ? View.GONE : View.VISIBLE);
        if (!editable) return;

        v.findViewById(R.id.btnEditar).setOnClickListener(b -> {
            hoja.dismiss();
            context.startActivity(NuevaTransaccionActivity.paraEditar(context, m));
        });

        v.findViewById(R.id.btnEliminar).setOnClickListener(b ->
                new MaterialAlertDialogBuilder(context)
                        .setTitle("¿Eliminar este movimiento?")
                        .setMessage(Moneda.conSigno(m.monto) + " · " + m.titulo()
                                + "\n\nEsta acción no se puede deshacer.")
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Eliminar", (d, w) -> {
                            Datos.eliminarMovimiento(m.id);
                            hoja.dismiss();
                            Toast.makeText(context, "Movimiento eliminado", Toast.LENGTH_SHORT).show();
                        })
                        .show());
    }

    /** Llena la sección "Dónde ocurrió". Devuelve el mapa si se dibujó uno. */
    private static MapView mostrarUbicacion(View v, Movimiento m) {
        Context context = v.getContext();
        TextView tvLugar = v.findViewById(R.id.tvLugar);
        View btnAbrir = v.findViewById(R.id.btnAbrirMapa);

        if (!m.tieneUbicacion()) {
            tvLugar.setText("No se registró la ubicación");
            tvLugar.setTextColor(context.getColor(R.color.ink_secondary));
            ((ImageView) v.findViewById(R.id.ivLugar)).setColorFilter(context.getColor(R.color.ink_muted));
            btnAbrir.setVisibility(View.GONE);
            return null;
        }

        double lat = m.lat, lng = m.lng;
        tvLugar.setText(m.lugar.isEmpty()
                ? String.format(Locale.ROOT, "%.5f, %.5f", lat, lng)
                : m.lugar);
        btnAbrir.setOnClickListener(b -> Ubicacion.abrirEnMapas(context, lat, lng));

        // Sin clave de Google Maps el mapa saldría en gris: se deja solo la dirección
        if (!Ubicacion.hayClaveMaps(context)) return null;

        FrameLayout contenedor = v.findViewById(R.id.contenedorMapa);
        contenedor.setVisibility(View.VISIBLE);

        // Modo liviano: una imagen del mapa, sin gestos, ideal dentro de una hoja que se arrastra
        MapView mapa = new MapView(context, new GoogleMapOptions().liteMode(true).mapToolbarEnabled(false));
        contenedor.addView(mapa, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mapa.onCreate(null);
        mapa.getMapAsync(googleMap -> {
            LatLng punto = new LatLng(lat, lng);
            googleMap.addMarker(new MarkerOptions().position(punto).title(m.titulo()));
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(punto, ZOOM_CALLE));
            googleMap.setOnMapClickListener(p -> Ubicacion.abrirEnMapas(context, lat, lng));
        });
        return mapa;
    }
}
