package com.example.miplata;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.IdRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Pantalla principal de la app. La barra inferior queda fija y las secciones
 * (Inicio, Historial, Análisis, Pagos) son Fragments que se muestran y se
 * esconden dentro de ella. Como no se destruyen al cambiar de pestaña, cada
 * sección conserva su scroll, filtros y periodo.
 */
public class PrincipalActivity extends AppCompatActivity {

    private static final String ESTADO_PESTANA = "pestana";
    /** Extra para abrir directo en Pagos (lo usa la notificación de pagos por vencer). */
    static final String EXTRA_ABRIR_PAGOS = "abrir_pagos";

    private BottomNavigationView barra;
    @IdRes private int pestanaActual = R.id.nav_inicio;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Sesion.requerir(this)) return;
        setContentView(R.layout.activity_principal);

        barra = findViewById(R.id.bottomNavigation);
        barra.setOnItemSelectedListener(item -> {
            mostrarSeccion(item.getItemId());
            return true;
        });
        // Tocar la pestaña en la que ya estás no hace nada (no recarga)
        barra.setOnItemReselectedListener(item -> { });

        findViewById(R.id.btnAgregar).setOnClickListener(v ->
                startActivity(new Intent(this, NuevaTransaccionActivity.class)));

        if (savedInstanceState != null) {
            pestanaActual = savedInstanceState.getInt(ESTADO_PESTANA, R.id.nav_inicio);
        } else if (getIntent().getBooleanExtra(EXTRA_ABRIR_PAGOS, false)) {
            pestanaActual = R.id.nav_recordatorios;
        }
        mostrarSeccion(pestanaActual);

        // "Atrás": desde otra pestaña vuelve a Inicio; desde Inicio sale de la app
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (pestanaActual != R.id.nav_inicio) {
                    irA(R.id.nav_inicio);
                } else {
                    finish();
                }
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(ESTADO_PESTANA, pestanaActual);
    }

    /** Cambia de pestaña desde una sección (ej. "Ver todos" en Inicio abre Historial). */
    void irA(@IdRes int pestana) {
        barra.setSelectedItemId(pestana); // dispara mostrarSeccion()
    }

    private void mostrarSeccion(@IdRes int pestana) {
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction t = fm.beginTransaction().setReorderingAllowed(true);

        // Esconde todas las secciones que ya existen…
        for (Fragment f : fm.getFragments()) {
            if (!f.isHidden()) t.hide(f);
        }
        // …y muestra la elegida (la crea solo la primera vez)
        String tag = "seccion_" + pestana;
        Fragment destino = fm.findFragmentByTag(tag);
        if (destino == null) {
            t.add(R.id.contenedorSecciones, crearSeccion(pestana), tag);
        } else {
            t.show(destino);
        }
        t.commit();

        pestanaActual = pestana;
        if (barra.getSelectedItemId() != pestana) barra.getMenu().findItem(pestana).setChecked(true);
    }

    private static Fragment crearSeccion(@IdRes int pestana) {
        if (pestana == R.id.nav_historial) return new HistorialFragment();
        if (pestana == R.id.nav_analisis) return new AnalisisFragment();
        if (pestana == R.id.nav_recordatorios) return new PagosFragment();
        return new InicioFragment();
    }
}
