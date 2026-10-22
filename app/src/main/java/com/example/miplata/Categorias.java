package com.example.miplata;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;

/**
 * Las categorías de la app, con su ícono y su color para gráficos.
 * Es la única fuente: Nueva transacción, Historial y Análisis leen de aquí.
 */
final class Categorias {

    static final class Categoria {
        final String nombre;
        @DrawableRes final int icono;
        @ColorRes final int color;

        Categoria(String nombre, @DrawableRes int icono, @ColorRes int color) {
            this.nombre = nombre;
            this.icono = icono;
            this.color = color;
        }
    }

    // El color de cada categoría es fijo (nunca depende del orden en el gráfico)
    // y no usa verde ni rojo, que están reservados para ingreso/gasto.
    static final Categoria[] GASTOS = {
            new Categoria("Alimentación", R.drawable.ic_restaurant, R.color.chart_cat_1),
            new Categoria("Transporte", R.drawable.ic_directions_car, R.color.chart_cat_2),
            new Categoria("Hogar & Serv.", R.drawable.ic_home, R.color.chart_cat_3),
            new Categoria("Salud", R.drawable.ic_favorite, R.color.chart_cat_4),
            new Categoria("Ocio & Viajes", R.drawable.ic_movie, R.color.chart_cat_5),
            new Categoria("Educación", R.drawable.ic_school, R.color.chart_cat_6)
    };

    static final Categoria[] INGRESOS = {
            new Categoria("Salario", R.drawable.ic_payments, R.color.income),
            new Categoria("Freelance", R.drawable.ic_laptop_mac, R.color.income),
            new Categoria("Remesa/Transf.", R.drawable.ic_move_to_inbox, R.color.income),
            new Categoria("Ventas/Negocio", R.drawable.ic_storefront, R.color.income),
            new Categoria("Inversiones", R.drawable.ic_trending_up, R.color.income),
            new Categoria("Otros ingresos", R.drawable.ic_savings, R.color.income)
    };

    private Categorias() {}

    static Categoria buscar(String nombre) {
        for (Categoria c : GASTOS) if (c.nombre.equals(nombre)) return c;
        for (Categoria c : INGRESOS) if (c.nombre.equals(nombre)) return c;
        return new Categoria(nombre == null ? "Otros" : nombre, R.drawable.ic_receipt, R.color.ink_muted);
    }
}
