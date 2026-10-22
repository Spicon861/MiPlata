package com.example.miplata;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import com.google.firebase.database.DataSnapshot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Las categorías de la app, con su ícono y su color para gráficos.
 * Es la única fuente: Nueva transacción, Historial, Análisis y Pagos leen de aquí.
 *
 * Además de las fijas, cada usuario puede crear las suyas ("Nueva" en el
 * formulario). Viven en usuarios/{uid}/categorias/{id} con nombre, icono (una
 * clave de ICONOS) y tipo ("gasto" o "ingreso").
 */
final class Categorias {

    static final class Categoria {
        final String nombre;
        @DrawableRes final int icono;
        @ColorRes final int color;
        /** Solo las creadas por el usuario tienen id (y se pueden eliminar). */
        @Nullable final String id;

        Categoria(String nombre, @DrawableRes int icono, @ColorRes int color) {
            this(nombre, icono, color, null);
        }

        Categoria(String nombre, @DrawableRes int icono, @ColorRes int color, @Nullable String id) {
            this.nombre = nombre;
            this.icono = icono;
            this.color = color;
            this.id = id;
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

    /**
     * Íconos que el usuario puede elegir para una categoría nueva. La clave es
     * lo que se guarda en Firebase, así que no se debe cambiar.
     */
    static final Map<String, Integer> ICONOS = new LinkedHashMap<>();

    static {
        ICONOS.put("carrito", R.drawable.ic_shopping_cart);
        ICONOS.put("cafe", R.drawable.ic_local_cafe);
        ICONOS.put("gasolina", R.drawable.ic_local_gas_station);
        ICONOS.put("medicina", R.drawable.ic_medication);
        ICONOS.put("musica", R.drawable.ic_music_note);
        ICONOS.put("playa", R.drawable.ic_beach);
        ICONOS.put("tarjeta", R.drawable.ic_credit_card);
        ICONOS.put("recibo", R.drawable.ic_receipt);
        ICONOS.put("suscripcion", R.drawable.ic_subscriptions);
        ICONOS.put("wifi", R.drawable.ic_wifi);
        ICONOS.put("agua", R.drawable.ic_water_drop);
        ICONOS.put("energia", R.drawable.ic_electric_bolt);
        ICONOS.put("edificio", R.drawable.ic_apartment);
        ICONOS.put("tienda", R.drawable.ic_storefront);
        ICONOS.put("ahorro", R.drawable.ic_savings);
        ICONOS.put("portatil", R.drawable.ic_laptop_mac);
    }

    /** Colores para las categorías creadas por el usuario (los mismos de los gráficos). */
    private static final int[] COLORES_PROPIAS = {
            R.color.chart_cat_1, R.color.chart_cat_2, R.color.chart_cat_3,
            R.color.chart_cat_4, R.color.chart_cat_5, R.color.chart_cat_6
    };

    // Las del usuario, que actualiza Datos cada vez que cambian en Firebase
    private static List<Categoria> propiasGasto = new ArrayList<>();
    private static List<Categoria> propiasIngreso = new ArrayList<>();

    private Categorias() {}

    static void usarPropias(List<Categoria> gastos, List<Categoria> ingresos) {
        propiasGasto = gastos;
        propiasIngreso = ingresos;
    }

    /** Las fijas y después las del usuario. */
    static List<Categoria> de(boolean gasto) {
        List<Categoria> todas = new ArrayList<>(Arrays.asList(gasto ? GASTOS : INGRESOS));
        todas.addAll(gasto ? propiasGasto : propiasIngreso);
        return todas;
    }

    /** Lee una categoría del usuario de Firebase; null si está incompleta. */
    @Nullable
    static Categoria desde(DataSnapshot s, boolean gasto) {
        String nombre = s.child("nombre").getValue(String.class);
        if (nombre == null || nombre.trim().isEmpty()) return null;
        Integer icono = ICONOS.get(s.child("icono").getValue(String.class));
        // El color sale del nombre: siempre el mismo para la misma categoría
        int color = gasto
                ? COLORES_PROPIAS[Math.abs(nombre.hashCode()) % COLORES_PROPIAS.length]
                : R.color.income;
        return new Categoria(nombre, icono == null ? R.drawable.ic_receipt : icono, color, s.getKey());
    }

    static Map<String, Object> aMapa(String nombre, String claveIcono, boolean gasto) {
        Map<String, Object> m = new HashMap<>();
        m.put("nombre", nombre);
        m.put("icono", claveIcono);
        m.put("tipo", gasto ? "gasto" : "ingreso");
        return m;
    }

    /** true si ya hay una categoría (fija o propia) con ese nombre, sin importar mayúsculas. */
    static boolean existe(String nombre) {
        for (boolean gasto : new boolean[]{true, false}) {
            for (Categoria c : de(gasto)) if (c.nombre.equalsIgnoreCase(nombre.trim())) return true;
        }
        return false;
    }

    static Categoria buscar(String nombre) {
        for (Categoria c : GASTOS) if (c.nombre.equals(nombre)) return c;
        for (Categoria c : INGRESOS) if (c.nombre.equals(nombre)) return c;
        for (Categoria c : propiasGasto) if (c.nombre.equals(nombre)) return c;
        for (Categoria c : propiasIngreso) if (c.nombre.equals(nombre)) return c;
        return new Categoria(nombre == null ? "Otros" : nombre, R.drawable.ic_receipt, R.color.ink_muted);
    }
}
