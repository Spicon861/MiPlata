package com.example.miplata;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Preferencias de la app que elige el usuario en Configuración: apariencia
 * (modo claro / oscuro) y moneda. Se guardan en el teléfono.
 */
final class Ajustes {

    static final int TEMA_SISTEMA = 0;
    static final int TEMA_CLARO = 1;
    static final int TEMA_OSCURO = 2;
    static final String[] NOMBRES_TEMA = {"Igual que el teléfono", "Claro", "Oscuro"};

    private static final String PREFS = "ajustes";
    private static final String TEMA = "tema";
    private static final String MONEDA = "moneda";

    private Ajustes() {}

    /** Aplica lo guardado. Se llama una vez al abrir la app (MiPlataApp). */
    static void cargar(Context context) {
        aplicarTema(getTema(context));
        Moneda.usar(getMoneda(context));
    }

    static int getTema(Context context) {
        return prefs(context).getInt(TEMA, TEMA_SISTEMA);
    }

    /** Guarda y aplica el tema: Android redibuja las pantallas abiertas con los nuevos colores. */
    static void setTema(Context context, int tema) {
        prefs(context).edit().putInt(TEMA, tema).apply();
        aplicarTema(tema);
    }

    private static void aplicarTema(int tema) {
        AppCompatDelegate.setDefaultNightMode(
                tema == TEMA_CLARO ? AppCompatDelegate.MODE_NIGHT_NO
                        : tema == TEMA_OSCURO ? AppCompatDelegate.MODE_NIGHT_YES
                        : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    static String getMoneda(Context context) {
        return prefs(context).getString(MONEDA, Moneda.DIVISAS[0].codigo);
    }

    static void setMoneda(Context context, String codigo) {
        prefs(context).edit().putString(MONEDA, codigo).apply();
        Moneda.usar(codigo);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
