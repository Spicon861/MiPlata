package com.example.miplata;

import androidx.annotation.ColorRes;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Formato único de dinero para toda la app, sin decimales.
 * Por defecto pesos colombianos ("$ 1.450.200"); el usuario puede elegir otra
 * moneda en Configuración. Cambiar de moneda solo cambia el símbolo y los
 * separadores: los montos guardados no se convierten.
 */
public final class Moneda {

    /** Una moneda que el usuario puede elegir. */
    static final class Divisa {
        final String codigo, nombre, simbolo;
        final Locale formato;

        Divisa(String codigo, String nombre, String simbolo, String idioma) {
            this.codigo = codigo;
            this.nombre = nombre;
            this.simbolo = simbolo;
            this.formato = Locale.forLanguageTag(idioma);
        }

        /** "Peso colombiano (COP)". */
        String etiqueta() {
            return nombre + " (" + codigo + ")";
        }
    }

    static final Divisa[] DIVISAS = {
            new Divisa("COP", "Peso colombiano", "$", "es-CO"),
            new Divisa("USD", "Dólar estadounidense", "US$", "en-US"),
            new Divisa("EUR", "Euro", "€", "es-ES"),
            new Divisa("MXN", "Peso mexicano", "$", "es-MX"),
            new Divisa("PEN", "Sol peruano", "S/", "es-PE"),
            new Divisa("CLP", "Peso chileno", "$", "es-CL"),
            new Divisa("ARS", "Peso argentino", "$", "es-AR")
    };

    private static Divisa actual = DIVISAS[0];
    /** Espacio que no se parte: el símbolo nunca queda en una línea y el número en otra. */
    private static final String ESPACIO = "\u00A0";

    private Moneda() {}

    /** Cambia la moneda de toda la app. Lo llama Ajustes al abrir la app y al elegir otra. */
    static void usar(String codigo) {
        actual = buscar(codigo);
    }

    static Divisa actual() {
        return actual;
    }

    static Divisa buscar(String codigo) {
        for (Divisa d : DIVISAS) if (d.codigo.equals(codigo)) return d;
        return DIVISAS[0];
    }

    /** El símbolo solo: "$", "US$", "€". */
    public static String simbolo() {
        return actual.simbolo;
    }

    public static String formatear(long monto) {
        NumberFormat formato = NumberFormat.getIntegerInstance(actual.formato);
        return actual.simbolo + ESPACIO + formato.format(Math.abs(monto));
    }

    /** Con signo explícito: "+$ 3.200.000" para ingresos, "-$ 84.200" para gastos. Cero va sin signo. */
    public static String conSigno(long monto) {
        if (monto == 0) return formatear(0);
        return (monto < 0 ? "-" : "+") + formatear(monto);
    }

    /** Corto para etiquetas de gráficos: "$ 300", "$ 60 mil", "$ 1,2 M". */
    public static String compacto(long monto) {
        long abs = Math.abs(monto);
        if (abs < 1_000) return actual.simbolo + ESPACIO + abs;
        if (abs < 1_000_000) return actual.simbolo + ESPACIO + Math.round(abs / 1_000.0) + " mil";
        NumberFormat formato = NumberFormat.getNumberInstance(actual.formato);
        formato.setMaximumFractionDigits(1);
        return actual.simbolo + ESPACIO + formato.format(abs / 1_000_000.0) + " M";
    }

    /** Verde si entra plata, rojo si sale. */
    @ColorRes
    public static int color(long monto) {
        return monto < 0 ? R.color.expense : R.color.income;
    }

    /** Fondo suave que acompaña a {@link #color(long)}. */
    @ColorRes
    public static int colorFondo(long monto) {
        return monto < 0 ? R.color.expense_container : R.color.income_container;
    }
}
