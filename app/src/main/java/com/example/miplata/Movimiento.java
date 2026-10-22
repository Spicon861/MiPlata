package com.example.miplata;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Un ingreso o gasto. El signo del monto decide el tipo:
 * positivo = ingreso (verde), negativo = gasto (rojo).
 *
 * En Firebase vive en usuarios/{uid}/movimientos/{id} con los campos
 * monto, categoria, cuenta, nota y fecha (milisegundos). Si se registró
 * dónde ocurrió, también lat, lng y lugar (ej. "Cra. 7 #32-16, Bogotá").
 */
class Movimiento {
    /** Clave en Firebase; null en los movimientos de la demo (no se pueden editar). */
    @Nullable String id;
    final long monto;
    final String categoria;
    final String cuenta;
    final String nota;
    final long fecha;
    /** Dónde ocurrió; null si no se registró la ubicación. */
    @Nullable final Double lat, lng;
    final String lugar;

    Movimiento(long monto, String categoria, String cuenta, String nota, long fecha) {
        this(monto, categoria, cuenta, nota, fecha, null, null, null);
    }

    Movimiento(long monto, String categoria, String cuenta, String nota, long fecha,
               @Nullable Double lat, @Nullable Double lng, @Nullable String lugar) {
        this.monto = monto;
        this.categoria = categoria;
        this.cuenta = cuenta == null ? "" : cuenta;
        this.nota = nota == null ? "" : nota;
        this.fecha = fecha;
        this.lat = lat;
        this.lng = lng;
        this.lugar = lugar == null ? "" : lugar;
    }

    /** Registrado con una fecha que todavía no llega (ej. un pago que se sabe que viene). */
    boolean esProgramado() {
        return fecha > System.currentTimeMillis();
    }

    boolean tieneUbicacion() {
        return lat != null && lng != null;
    }

    boolean esGasto() {
        return monto < 0;
    }

    /** Lo que se muestra en grande: la nota si la hay, si no la categoría. */
    String titulo() {
        return nota.isEmpty() ? categoria : nota;
    }

    /**
     * Línea secundaria: "09:15 · Nequi". La hora va primero para que no se
     * corte cuando el nombre de la cuenta es largo.
     */
    String detalle() {
        // El día ya lo muestra el título del grupo; aquí basta con la hora
        String hora = Fechas.hora(fecha);
        String cuando = esProgramado() ? "Programado · " + hora : hora;
        return cuenta.isEmpty() ? cuando : cuando + " · " + cuenta;
    }

    @DrawableRes
    int icono() {
        return Categorias.buscar(categoria).icono;
    }

    Map<String, Object> aMapa() {
        Map<String, Object> m = new HashMap<>();
        m.put("monto", monto);
        m.put("categoria", categoria);
        m.put("cuenta", cuenta);
        m.put("nota", nota);
        m.put("fecha", fecha);
        if (tieneUbicacion()) {
            m.put("lat", lat);
            m.put("lng", lng);
            m.put("lugar", lugar);
        }
        return m;
    }

    /** Crea la fila visual (item_movimiento.xml) para este movimiento. Al tocarla muestra el detalle. */
    View crearFila(LayoutInflater inflater, ViewGroup padre) {
        View fila = inflater.inflate(R.layout.item_movimiento, padre, false);
        ((ImageView) fila.findViewById(R.id.ivIcono)).setImageResource(icono());
        ((TextView) fila.findViewById(R.id.tvNombre)).setText(titulo());
        ((TextView) fila.findViewById(R.id.tvDetalle)).setText(detalle());
        TextView tvMonto = fila.findViewById(R.id.tvMonto);
        tvMonto.setText(Moneda.conSigno(monto));
        tvMonto.setTextColor(fila.getContext().getColor(Moneda.color(monto)));
        fila.setOnClickListener(v -> DetalleMovimiento.mostrar(v.getContext(), this));
        return fila;
    }
}
