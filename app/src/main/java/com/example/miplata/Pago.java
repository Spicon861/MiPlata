package com.example.miplata;

import androidx.annotation.ColorRes;
import androidx.annotation.Nullable;

import com.google.firebase.database.DataSnapshot;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

/**
 * Un pago programado (factura, arriendo, suscripción): un recordatorio de algo
 * que hay que pagar en una fecha. Al marcarlo como pagado se registra el gasto
 * y, si se repite, pasa a la siguiente fecha.
 *
 * En Firebase vive en usuarios/{uid}/pagos/{id} con los campos nombre, monto
 * (positivo), categoria, cuenta, vence (milisegundos), frecuencia, pagado y
 * ultimoPago.
 */
class Pago {

    static final String UNA_VEZ = "una_vez";
    static final String SEMANAL = "semanal";
    static final String MENSUAL = "mensual";
    static final String ANUAL = "anual";
    static final String[] FRECUENCIAS = {UNA_VEZ, SEMANAL, MENSUAL, ANUAL};
    static final String[] NOMBRES_FRECUENCIA = {"Una vez", "Semanal", "Mensual", "Anual"};

    /** Días antes del vencimiento en que un pago pasa a "Por vencer". */
    static final int DIAS_AVISO = 7;

    /** Ámbar = vencido o por vencer, gris = más adelante, verde = ya pagado. El rojo queda para los gastos. */
    enum Estado {
        VENCIDO("Vencido", R.color.warning, R.color.warning_container),
        POR_VENCER("Por vencer", R.color.warning, R.color.warning_container),
        PROXIMO("Programado", R.color.ink_secondary, R.color.neutral_container),
        PAGADO("Pagado", R.color.income, R.color.income_container);

        final String etiqueta;
        @ColorRes final int color, fondo;

        Estado(String etiqueta, @ColorRes int color, @ColorRes int fondo) {
            this.etiqueta = etiqueta;
            this.color = color;
            this.fondo = fondo;
        }
    }

    /** null en los de la demo (no se pueden cambiar). */
    @Nullable String id;
    final String nombre;
    final long monto;
    final String categoria;
    final String cuenta;
    /** Próxima fecha en que hay que pagar. */
    final long vence;
    final String frecuencia;
    /** Solo los de una vez quedan pagados para siempre; los que se repiten avanzan de fecha. */
    final boolean pagado;
    @Nullable final Long ultimoPago;

    Pago(String nombre, long monto, String categoria, String cuenta, long vence,
         String frecuencia, boolean pagado, @Nullable Long ultimoPago) {
        this.nombre = nombre == null ? "" : nombre;
        this.monto = Math.abs(monto);
        this.categoria = categoria == null ? "Hogar & Serv." : categoria;
        this.cuenta = cuenta == null ? "" : cuenta;
        this.vence = vence;
        this.frecuencia = frecuencia == null ? UNA_VEZ : frecuencia;
        this.pagado = pagado;
        this.ultimoPago = ultimoPago;
    }

    /** Lee un pago de Firebase; null si está incompleto. */
    @Nullable
    static Pago desde(DataSnapshot s) {
        Long monto = s.child("monto").getValue(Long.class);
        Long vence = s.child("vence").getValue(Long.class);
        if (monto == null || vence == null) return null;
        Boolean pagado = s.child("pagado").getValue(Boolean.class);
        Pago p = new Pago(
                s.child("nombre").getValue(String.class), monto,
                s.child("categoria").getValue(String.class),
                s.child("cuenta").getValue(String.class), vence,
                s.child("frecuencia").getValue(String.class),
                pagado != null && pagado,
                s.child("ultimoPago").getValue(Long.class));
        p.id = s.getKey();
        return p;
    }

    Map<String, Object> aMapa() {
        Map<String, Object> m = new HashMap<>();
        m.put("nombre", nombre);
        m.put("monto", monto);
        m.put("categoria", categoria);
        m.put("cuenta", cuenta);
        m.put("vence", vence);
        m.put("frecuencia", frecuencia);
        m.put("pagado", pagado);
        m.put("ultimoPago", ultimoPago);
        return m;
    }

    boolean seRepite() {
        return !UNA_VEZ.equals(frecuencia);
    }

    Estado estado() {
        if (pagado) return Estado.PAGADO;
        long hoy = Fechas.inicioDia(System.currentTimeMillis());
        long dia = Fechas.inicioDia(vence);
        if (dia < hoy) return Estado.VENCIDO;
        if (diasPara() <= DIAS_AVISO) return Estado.POR_VENCER;
        return Estado.PROXIMO;
    }

    /** Días que faltan para el vencimiento (negativo si ya pasó). */
    int diasPara() {
        long hoy = Fechas.inicioDia(System.currentTimeMillis());
        return (int) Math.round((Fechas.inicioDia(vence) - hoy) / (24.0 * 60 * 60 * 1000));
    }

    /** "Vence hoy", "Vence mañana", "Vence en 5 días", "Venció hace 2 días", "Pagado el 3 oct". */
    String cuando() {
        if (pagado) return ultimoPago == null ? "Pagado" : "Pagado el " + Fechas.diaMes(ultimoPago);
        int dias = diasPara();
        String fecha = Fechas.diaMes(vence);
        if (dias == 0) return fecha + " · vence hoy";
        if (dias == 1) return fecha + " · vence mañana";
        if (dias > 1) return fecha + " · en " + dias + " días";
        if (dias == -1) return fecha + " · venció ayer";
        return fecha + " · venció hace " + (-dias) + " días";
    }

    String nombreFrecuencia() {
        for (int i = 0; i < FRECUENCIAS.length; i++) {
            if (FRECUENCIAS[i].equals(frecuencia)) return NOMBRES_FRECUENCIA[i];
        }
        return NOMBRES_FRECUENCIA[0];
    }

    /** Siguiente vencimiento después de pagar (mismo día del mes, de la semana o del año). */
    long siguienteVence() {
        Calendar c = Fechas.ahora();
        c.setTimeInMillis(vence);
        if (SEMANAL.equals(frecuencia)) c.add(Calendar.WEEK_OF_YEAR, 1);
        else if (MENSUAL.equals(frecuencia)) c.add(Calendar.MONTH, 1);
        else if (ANUAL.equals(frecuencia)) c.add(Calendar.YEAR, 1);
        return c.getTimeInMillis();
    }

    /**
     * Cómo queda el pago después de marcarlo como pagado: los que se repiten
     * pasan a la siguiente fecha; los de una vez quedan en "Pagados".
     */
    Pago despuesDePagar(long cuando) {
        Pago p = seRepite()
                ? new Pago(nombre, monto, categoria, cuenta, siguienteVence(), frecuencia, false, cuando)
                : new Pago(nombre, monto, categoria, cuenta, vence, frecuencia, true, cuando);
        p.id = id;
        return p;
    }

    /** El gasto que se registra al pagar. */
    Movimiento comoMovimiento(long cuando) {
        return new Movimiento(-monto, categoria, cuenta, nombre, cuando);
    }
}
