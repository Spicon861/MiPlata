package com.example.miplata;

import androidx.annotation.ColorRes;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Formato único de dinero para toda la app: pesos colombianos (COP),
 * sin decimales y con punto como separador de miles. Ej: "$ 1.450.200".
 */
public final class Moneda {

    private static final Locale COLOMBIA = Locale.forLanguageTag("es-CO");

    private Moneda() {}

    public static String formatear(long pesos) {
        NumberFormat formato = NumberFormat.getIntegerInstance(COLOMBIA);
        return "$ " + formato.format(Math.abs(pesos));
    }

    /** Con signo explícito: "+$ 3.200.000" para ingresos, "-$ 84.200" para gastos. Cero va sin signo. */
    public static String conSigno(long pesos) {
        if (pesos == 0) return formatear(0);
        return (pesos < 0 ? "-" : "+") + formatear(pesos);
    }

    /** Corto para etiquetas de gráficos: "$ 300", "$ 60 mil", "$ 1,2 M". */
    public static String compacto(long pesos) {
        long abs = Math.abs(pesos);
        if (abs < 1_000) return "$ " + abs;
        if (abs < 1_000_000) return "$ " + Math.round(abs / 1_000.0) + " mil";
        NumberFormat formato = NumberFormat.getNumberInstance(COLOMBIA);
        formato.setMaximumFractionDigits(1);
        return "$ " + formato.format(abs / 1_000_000.0) + " M";
    }

    /** Verde si entra plata, rojo si sale. */
    @ColorRes
    public static int color(long pesos) {
        return pesos < 0 ? R.color.expense : R.color.income;
    }

    /** Fondo suave que acompaña a {@link #color(long)}. */
    @ColorRes
    public static int colorFondo(long pesos) {
        return pesos < 0 ? R.color.expense_container : R.color.income_container;
    }
}
