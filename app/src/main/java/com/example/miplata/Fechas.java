package com.example.miplata;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Fechas en español de Colombia: rangos de día/semana/mes y textos para mostrar. */
final class Fechas {

    static final Locale CO = Locale.forLanguageTag("es-CO");

    private Fechas() {}

    static Calendar ahora() {
        return Calendar.getInstance(CO);
    }

    /** Inicio del día (00:00) de la fecha dada. */
    static long inicioDia(long fecha) {
        Calendar c = ahora();
        c.setTimeInMillis(fecha);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Inicio de la semana actual (lunes 00:00). */
    static long inicioSemana() {
        Calendar c = ahora();
        c.setTimeInMillis(inicioDia(c.getTimeInMillis()));
        int dia = c.get(Calendar.DAY_OF_WEEK);
        int desdeLunes = (dia + 5) % 7; // lunes=0 … domingo=6
        c.add(Calendar.DAY_OF_MONTH, -desdeLunes);
        return c.getTimeInMillis();
    }

    /** Inicio del mes desplazado `meses` desde el actual (0 = este mes, -1 = el anterior). */
    static long inicioMes(int meses) {
        Calendar c = ahora();
        c.setTimeInMillis(inicioDia(c.getTimeInMillis()));
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, meses);
        return c.getTimeInMillis();
    }

    static long inicioAnio() {
        Calendar c = ahora();
        c.setTimeInMillis(inicioMes(0));
        c.set(Calendar.MONTH, Calendar.JANUARY);
        return c.getTimeInMillis();
    }

    /** Lunes=0 … domingo=6. */
    static int diaSemana(long fecha) {
        Calendar c = ahora();
        c.setTimeInMillis(fecha);
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }

    /** "Hoy", "Ayer" o "12 de octubre". */
    static String tituloDia(long fecha) {
        long hoy = inicioDia(System.currentTimeMillis());
        long dia = inicioDia(fecha);
        if (dia == hoy) return "Hoy";
        if (dia == hoy - 24L * 60 * 60 * 1000) return "Ayer";
        if (dia == hoy + 24L * 60 * 60 * 1000) return "Mañana";
        return new SimpleDateFormat("d 'de' MMMM", CO).format(new Date(fecha));
    }

    /** "Octubre 2026". */
    static String mesAnio(long fecha) {
        return mayuscula(new SimpleDateFormat("MMMM yyyy", CO).format(new Date(fecha)));
    }

    /** "octubre". */
    static String mes(long fecha) {
        return new SimpleDateFormat("MMMM", CO).format(new Date(fecha));
    }

    /** "3 oct". */
    static String diaMes(long fecha) {
        return new SimpleDateFormat("d MMM", CO).format(new Date(fecha)).replace(".", "");
    }

    /** "Jueves 22 de octubre de 2026". */
    static String diaCompleto(long fecha) {
        return mayuscula(new SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy", CO).format(new Date(fecha)));
    }

    /** "1:52 p. m." */
    static String hora12(long fecha) {
        return new SimpleDateFormat("h:mm a", CO).format(new Date(fecha));
    }

    /** "14:32". */
    static String hora(long fecha) {
        return new SimpleDateFormat("HH:mm", CO).format(new Date(fecha));
    }

    static String mayuscula(String texto) {
        return texto.isEmpty() ? texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
