package com.example.miplata;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.TilesOverlay;

import java.util.Locale;

/**
 * Hoja inferior con el detalle de un movimiento (sheet_movimiento.xml):
 * todos sus datos, dónde ocurrió (con mapa de OpenStreetMap) y los botones
 * Editar y Eliminar.
 */
final class DetalleMovimiento {

    private static final double ZOOM_CALLE = 17.0;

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
            hoja.setOnShowListener(d -> mapa.onResume());
            hoja.setOnDismissListener(d -> {
                mapa.onPause();
                mapa.onDetach();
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

        FrameLayout contenedor = v.findViewById(R.id.contenedorMapa);
        contenedor.setVisibility(View.VISIBLE);

        Ubicacion.prepararMapa(context);
        MapView mapa = new MapView(context);
        mapa.setTileSource(TileSourceFactory.MAPNIK);
        mapa.setContentDescription("Mapa de dónde ocurrió: " + tvLugar.getText()
                + ". Toca para abrirlo en una app de mapas.");
        // Sin botones de zoom ni gestos: es una vista fija, así la hoja se arrastra sin mover el mapa
        mapa.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.NEVER);
        mapa.setMultiTouchControls(false);
        GeoPoint punto = new GeoPoint(lat, lng);
        mapa.getController().setZoom(ZOOM_CALLE);
        mapa.getController().setCenter(punto);

        Marker pin = new Marker(mapa);
        pin.setPosition(punto);
        pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        pin.setTitle(m.titulo());
        pin.setInfoWindow(null);
        mapa.getOverlays().add(pin);
        // En modo oscuro se invierten los colores del mapa para que no encandile
        boolean oscuro = (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (oscuro) mapa.getOverlayManager().getTilesOverlay().setColorFilter(TilesOverlay.INVERT_COLORS);

        // OpenStreetMap pide mostrar el crédito "© OpenStreetMap contributors";
        // claro sobre el mapa oscuro y oscuro sobre el claro, para que se lea
        CopyrightOverlay credito = new CopyrightOverlay(context);
        credito.setTextColor(oscuro ? Color.WHITE : Color.BLACK);
        mapa.getOverlays().add(credito);

        tocarParaAbrir(mapa, lat, lng);
        contenedor.addView(mapa, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return mapa;
    }

    /** Un toque en el mapa lo abre en una app de mapas; arrastrar no lo mueve. */
    @SuppressLint("ClickableViewAccessibility")
    private static void tocarParaAbrir(MapView mapa, double lat, double lng) {
        mapa.setOnTouchListener((vista, evento) -> {
            if (evento.getAction() == MotionEvent.ACTION_UP) vista.performClick();
            return true;
        });
        mapa.setOnClickListener(vista -> Ubicacion.abrirEnMapas(vista.getContext(), lat, lng));
    }
}
