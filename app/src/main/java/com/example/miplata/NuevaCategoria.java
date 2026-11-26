package com.example.miplata;

import android.content.Context;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Map;

/** Diálogo para crear una categoría propia (nombre + ícono) desde el formulario de movimientos. */
final class NuevaCategoria {

    interface AlCrear {
        void creada(String nombre);
    }

    private NuevaCategoria() {}

    static void mostrar(Context context, boolean gasto, AlCrear alCrear) {
        View campos = LayoutInflater.from(context).inflate(R.layout.dialog_categoria, null, false);
        TextInputLayout til = campos.findViewById(R.id.tilNombre);
        TextInputEditText et = campos.findViewById(R.id.etNombre);
        GridLayout grid = campos.findViewById(R.id.gridIconos);

        // Grilla de íconos: el elegido se marca con el color del tipo (rojo gasto / verde ingreso)
        String[] elegido = {Categorias.ICONOS.keySet().iterator().next()};
        int tamano = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 48,
                context.getResources().getDisplayMetrics());
        int margen = tamano / 8;
        for (Map.Entry<String, Integer> icono : Categorias.ICONOS.entrySet()) {
            ImageView iv = (ImageView) LayoutInflater.from(context)
                    .inflate(R.layout.item_icono_categoria, grid, false);
            iv.setImageResource(icono.getValue());
            iv.setTag(icono.getKey());
            // Tamaño fijo: dentro de un diálogo las columnas con peso se estiran mal
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = tamano;
            lp.height = tamano;
            lp.setMargins(margen, margen, margen, margen);
            iv.setOnClickListener(v -> {
                elegido[0] = icono.getKey();
                marcar(context, grid, elegido[0], gasto);
            });
            grid.addView(iv, lp);
        }
        marcar(context, grid, elegido[0], gasto);

        AlertDialog dialogo = new MaterialAlertDialogBuilder(context)
                .setTitle(gasto ? "Nueva categoría de gasto" : "Nueva categoría de ingreso")
                .setView(campos)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Crear", null) // se maneja abajo para no cerrar si hay error
                .show();
        Navegacion.alPulsarListo(et, () -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick());
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            String nombre = et.getText() == null ? "" : et.getText().toString().trim();
            if (nombre.isEmpty()) {
                til.setError("Escribe un nombre");
                return;
            }
            if (Categorias.existe(nombre)) {
                til.setError("Ya existe una categoría con ese nombre");
                return;
            }
            Datos.guardarCategoria(nombre, elegido[0], gasto);
            alCrear.creada(nombre);
            dialogo.dismiss();
        });
    }

    private static void marcar(Context context, GridLayout grid, String clave, boolean gasto) {
        for (int i = 0; i < grid.getChildCount(); i++) {
            ImageView iv = (ImageView) grid.getChildAt(i);
            boolean sel = clave.equals(iv.getTag());
            iv.setBackgroundTintList(context.getColorStateList(
                    sel ? (gasto ? R.color.expense : R.color.income) : R.color.neutral_container));
            iv.setColorFilter(context.getColor(sel ? R.color.white : R.color.neutral_icon));
            iv.setContentDescription(sel ? "Ícono elegido" : "Elegir este ícono");
        }
    }
}
