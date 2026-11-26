package com.example.miplata;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Piezas de interfaz compartidas entre las secciones (chips, estados vacíos). */
final class Navegacion {

    private Navegacion() {}

    /**
     * El botón "Listo" del teclado en el último campo de un formulario hace lo
     * mismo que el botón principal (guardar, iniciar sesión…), sin tener que
     * cerrar el teclado y buscarlo.
     */
    static void alPulsarListo(TextView campo, Runnable accion) {
        campo.setOnEditorActionListener((v, idAccion, evento) -> {
            if (idAccion != EditorInfo.IME_ACTION_DONE) return false;
            accion.run();
            return true;
        });
    }

    /**
     * Factor de la letra del sistema (1.0 = normal, 1.3 = grande…). Los gráficos
     * (MPAndroidChart) miden su texto en dp, así que se multiplica por esto para
     * que crezcan igual que el resto de textos de la app.
     */
    static float escalaTexto(android.content.Context context) {
        return context.getResources().getConfiguration().fontScale;
    }

    /** Crea un estado vacío (item_vacio.xml) con ícono, título y texto. */
    static View crearVacio(ViewGroup padre, int icono, String titulo, String texto) {
        View v = LayoutInflater.from(padre.getContext()).inflate(R.layout.item_vacio, padre, false);
        ((ImageView) v.findViewById(R.id.ivVacio)).setImageResource(icono);
        ((TextView) v.findViewById(R.id.tvVacioTitulo)).setText(titulo);
        ((TextView) v.findViewById(R.id.tvVacioTexto)).setText(texto);
        return v;
    }

    /** Interfaz para reaccionar cuando el usuario toca un chip. */
    interface AlElegirChip {
        void elegido(int posicion);
    }

    /** Llena un contenedor con chips de filtro; el primero queda seleccionado. */
    static void crearChips(LinearLayout contenedor, String[] etiquetas, AlElegirChip alElegir) {
        crearChips(contenedor, etiquetas, 0, alElegir);
    }

    static void crearChips(LinearLayout contenedor, String[] etiquetas, int seleccionInicial,
                           AlElegirChip alElegir) {
        contenedor.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(contenedor.getContext());
        for (int i = 0; i < etiquetas.length; i++) {
            TextView chip = (TextView) inflater.inflate(R.layout.item_chip, contenedor, false);
            chip.setText(etiquetas[i]);
            chip.setSelected(i == seleccionInicial);
            final int posicion = i;
            chip.setOnClickListener(v -> {
                for (int j = 0; j < contenedor.getChildCount(); j++) {
                    contenedor.getChildAt(j).setSelected(j == posicion);
                }
                alElegir.elegido(posicion);
            });
            contenedor.addView(chip);
        }
    }
}
