package com.example.miplata;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Sección Pagos: recordatorios de facturas (por ahora solo en la demo). */
public class PagosFragment extends Fragment {

    /** Ámbar = por vencer, gris = programado, verde = ya pagado. El rojo queda para los gastos. */
    private enum Estado {
        POR_VENCER("Por vencer", R.color.warning, R.color.warning_container),
        PROGRAMADO("Programado", R.color.ink_secondary, R.color.neutral_container),
        PAGADO("Pagado", R.color.income, R.color.income_container);

        final String etiqueta;
        final int color, fondo;

        Estado(String etiqueta, int color, int fondo) {
            this.etiqueta = etiqueta;
            this.color = color;
            this.fondo = fondo;
        }
    }

    private static class Recordatorio {
        final String nombre, fecha;
        final long monto;
        @DrawableRes final int icono;
        final Estado estado;

        Recordatorio(String nombre, String fecha, long monto, @DrawableRes int icono, Estado estado) {
            this.nombre = nombre;
            this.fecha = fecha;
            this.monto = monto;
            this.icono = icono;
            this.estado = estado;
        }
    }

    private View vista;
    private LinearLayout historialContent;
    private Datos.Suscripcion suscripcion;
    private boolean historialVisible = false;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_pagos, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vista = view;
        historialContent = view.findViewById(R.id.historialContent);

        view.findViewById(R.id.btnNuevoRecordatorio).setOnClickListener(v -> Toast.makeText(requireContext(),
                "Disponible en una próxima versión", Toast.LENGTH_SHORT).show());
        view.findViewById(R.id.toggleHistorial).setOnClickListener(v -> toggleHistorial());

        FrameLayout vacio = view.findViewById(R.id.vacioPagos);
        vacio.addView(Navegacion.crearVacio(vacio, R.drawable.ic_calendar_today,
                "Aún no tienes pagos programados",
                "Pronto podrás crear recordatorios para tus facturas y suscripciones."));

        // Recordatorios de la demo, con fechas relativas a hoy
        // (crear recordatorios propios llega en una próxima versión)
        List<Recordatorio> porVencer = new ArrayList<>();
        porVencer.add(new Recordatorio("Energía · Enel", vence(2), 185_000, R.drawable.ic_electric_bolt, Estado.POR_VENCER));
        porVencer.add(new Recordatorio("Internet · Claro", vence(6), 110_000, R.drawable.ic_wifi, Estado.POR_VENCER));

        List<Recordatorio> proximos = new ArrayList<>();
        proximos.add(new Recordatorio("Arriendo", fecha(16) + " · mensual", 950_000, R.drawable.ic_apartment, Estado.PROGRAMADO));
        proximos.add(new Recordatorio("Netflix + Spotify", fecha(19) + " · débito automático", 45_000, R.drawable.ic_subscriptions, Estado.PROGRAMADO));

        List<Recordatorio> pagados = new ArrayList<>();
        pagados.add(new Recordatorio("Acueducto", "Pagado el " + fecha(-2), 85_000, R.drawable.ic_water_drop, Estado.PAGADO));

        mostrarResumen(porVencer, proximos);
        llenar(view.findViewById(R.id.vencenProntoContainer), porVencer);
        llenar(view.findViewById(R.id.proximasSemanasContainer), proximos);
        llenar(historialContent, pagados);
        ((TextView) view.findViewById(R.id.tvPagadosTitulo)).setText("Pagados (" + pagados.size() + ")");
    }

    @Override
    public void onStart() {
        super.onStart();
        suscripcion = Datos.escuchar(estado -> {
            Demo.configurarAviso(vista, estado.demo);
            vista.findViewById(R.id.contenidoPagos).setVisibility(estado.demo ? View.VISIBLE : View.GONE);
            vista.findViewById(R.id.vacioPagos).setVisibility(estado.demo ? View.GONE : View.VISIBLE);
        });
    }

    @Override
    public void onStop() {
        super.onStop();
        if (suscripcion != null) suscripcion.cancelar();
    }

    /** "16 oct" para dentro de `dias` días (negativo = hace días). */
    private static String fecha(int dias) {
        long cuando = System.currentTimeMillis() + dias * 24L * 60 * 60 * 1000;
        return new SimpleDateFormat("d MMM", Fechas.CO).format(new Date(cuando)).replace(".", "");
    }

    private static String vence(int dias) {
        return fecha(dias) + " · en " + dias + " días";
    }

    private void mostrarResumen(List<Recordatorio> porVencer, List<Recordatorio> proximos) {
        long total = 0;
        for (Recordatorio r : porVencer) total += r.monto;
        for (Recordatorio r : proximos) total += r.monto;

        ((TextView) vista.findViewById(R.id.tvResumenTitulo)).setText(
                "Por pagar en " + Fechas.mes(System.currentTimeMillis()));
        ((TextView) vista.findViewById(R.id.tvTotalPorPagar)).setText(Moneda.formatear(total));
        ((TextView) vista.findViewById(R.id.tvUrgentes)).setText(
                porVencer.size() == 1 ? "1 vence esta semana" : porVencer.size() + " vencen esta semana");
    }

    private void llenar(LinearLayout contenedor, List<Recordatorio> recordatorios) {
        contenedor.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Recordatorio r : recordatorios) {
            contenedor.addView(crearTarjeta(inflater, contenedor, r));
        }
    }

    private View crearTarjeta(LayoutInflater inflater, LinearLayout padre, Recordatorio r) {
        View card = inflater.inflate(R.layout.item_recordatorio, padre, false);
        ((ImageView) card.findViewById(R.id.ivIcono)).setImageResource(r.icono);
        ((TextView) card.findViewById(R.id.tvNombre)).setText(r.nombre);
        ((TextView) card.findViewById(R.id.tvFecha)).setText(r.fecha);
        ((TextView) card.findViewById(R.id.tvMonto)).setText(Moneda.formatear(r.monto));

        TextView tvEstado = card.findViewById(R.id.tvEstado);
        tvEstado.setText(r.estado.etiqueta);
        tvEstado.setTextColor(requireContext().getColor(r.estado.color));
        tvEstado.setBackgroundTintList(requireContext().getColorStateList(r.estado.fondo));

        View btnPagar = card.findViewById(R.id.btnPagar);
        if (r.estado == Estado.POR_VENCER) {
            btnPagar.setVisibility(View.VISIBLE);
            btnPagar.setOnClickListener(v -> Toast.makeText(requireContext(),
                    "Disponible en una próxima versión", Toast.LENGTH_SHORT).show());
        }
        return card;
    }

    private void toggleHistorial() {
        historialVisible = !historialVisible;
        historialContent.setVisibility(historialVisible ? View.VISIBLE : View.GONE);
        vista.findViewById(R.id.accordionIcon).setRotation(historialVisible ? 180f : 0f);
    }
}
