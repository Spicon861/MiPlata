package com.example.miplata;

import android.content.Context;
import android.view.View;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Modo demo: datos de ejemplo para conocer la app antes de usarla.
 *
 * Los datos de ejemplo se generan aquí, en el teléfono; nunca se guardan en
 * Firebase. Por eso salir de la demo no borra nada: solo se deja de mostrarlos.
 */
final class Demo {

    private static final long HORA = 60L * 60 * 1000;
    private static final long DIA = 24 * HORA;

    private Demo() {}

    static List<Movimiento> movimientos() {
        List<Movimiento> l = new ArrayList<>();
        l.add(m(0, 11, 42, -185_000, "Alimentación", "Tarjeta débito", "Carulla Express",
                4.6486, -74.0628, "Cra. 7 #61-47, Bogotá"));
        l.add(m(0, 9, 15, 1_200_000, "Freelance", "Nequi", "Transferencia freelance"));
        l.add(m(0, 8, 4, -14_500, "Alimentación", "Efectivo", "Café Juan Valdez",
                4.6667, -74.0532, "Cl. 82 #12-15, Bogotá"));
        l.add(m(1, 18, 0, 3_650_000, "Salario", "Bancolombia", "Nómina quincenal"));
        l.add(m(1, 14, 30, -80_000, "Transporte", "Tarjeta crédito", "Estación Terpel",
                4.6957, -74.0471, "Autopista Norte #106, Bogotá"));
        l.add(m(1, 10, 18, -32_400, "Salud", "Efectivo", "Drogas La Rebaja",
                4.6282, -74.0654, "Cra. 13 #32-51, Bogotá"));
        l.add(m(2, 16, 12, -85_000, "Hogar & Serv.", "PSE", "Factura acueducto"));
        l.add(m(2, 1, 0, -24_900, "Ocio & Viajes", "Débito automático", "Spotify Dúo"));
        l.add(m(3, 20, 45, -38_000, "Ocio & Viajes", "Tarjeta débito", "Cine",
                4.6667, -74.0525, "Centro Comercial Andino, Bogotá"));
        l.add(m(3, 7, 50, -22_000, "Transporte", "Nequi", "Uber"));
        l.add(m(4, 19, 10, -56_300, "Alimentación", "Efectivo", "Tienda D1",
                4.6097, -74.0817, "Cl. 19 #4-20, Bogotá"));
        l.add(m(5, 9, 0, -320_000, "Educación", "PSE", "Curso de inglés"));
        l.add(m(6, 21, 5, -45_900, "Alimentación", "Tarjeta crédito", "Rappi"));
        l.add(m(8, 10, 30, -142_000, "Hogar & Serv.", "PSE", "Energía · Enel"));
        l.add(m(10, 15, 0, 450_000, "Ventas/Negocio", "Nequi", "Venta bicicleta"));
        l.add(m(12, 17, 20, -90_000, "Transporte", "Tarjeta crédito", "Gasolina"));
        l.add(m(15, 18, 0, 3_650_000, "Salario", "Bancolombia", "Nómina quincenal"));
        l.add(m(16, 9, 0, -950_000, "Hogar & Serv.", "Transferencia", "Arriendo"));
        l.add(m(18, 11, 0, -120_000, "Salud", "Tarjeta débito", "Odontólogo"));
        l.add(m(20, 12, 40, -230_000, "Alimentación", "Tarjeta débito", "Mercado Éxito",
                4.6765, -74.0480, "Cl. 80 #11-42, Bogotá"));
        Datos.ordenar(l);
        return l;
    }

    /** Pagos programados de ejemplo, con fechas relativas a hoy. */
    static List<Pago> pagos() {
        long hoy = Fechas.inicioDia(System.currentTimeMillis());
        List<Pago> l = new ArrayList<>();
        l.add(new Pago("Energía · Enel", 185_000, "Hogar & Serv.", "PSE",
                hoy + 2 * DIA, Pago.MENSUAL, false, null));
        l.add(new Pago("Internet · Claro", 110_000, "Hogar & Serv.", "Débito automático",
                hoy + 6 * DIA, Pago.MENSUAL, false, null));
        l.add(new Pago("Arriendo", 950_000, "Hogar & Serv.", "Transferencia",
                hoy + 16 * DIA, Pago.MENSUAL, false, null));
        l.add(new Pago("Netflix + Spotify", 45_000, "Ocio & Viajes", "Tarjeta crédito",
                hoy + 19 * DIA, Pago.MENSUAL, false, null));
        l.add(new Pago("Acueducto", 85_000, "Hogar & Serv.", "PSE",
                hoy - 2 * DIA, Pago.UNA_VEZ, true, hoy - 2 * DIA));
        return l;
    }

    /** Movimiento de hace `dias` días a la hora indicada (nunca en el futuro). */
    private static Movimiento m(int dias, int hora, int minuto, long monto,
                                String categoria, String cuenta, String nota) {
        return new Movimiento(monto, categoria, cuenta, nota, fecha(dias, hora, minuto));
    }

    /** Igual, pero con el lugar donde ocurrió. */
    private static Movimiento m(int dias, int hora, int minuto, long monto,
                                String categoria, String cuenta, String nota,
                                double lat, double lng, String lugar) {
        return new Movimiento(monto, categoria, cuenta, nota, fecha(dias, hora, minuto), lat, lng, lugar);
    }

    private static long fecha(int dias, int hora, int minuto) {
        long ahora = System.currentTimeMillis();
        long fecha = Fechas.inicioDia(ahora - dias * DIA) + hora * HORA + minuto * 60_000L;
        if (fecha > ahora) fecha = ahora - (dias + 1) * 5 * 60_000L;
        return fecha;
    }

    /**
     * Muestra u oculta el aviso de demo (banner_demo.xml) de una sección.
     * Su botón pregunta antes de salir de la demo.
     */
    static void configurarAviso(View seccion, boolean enDemo) {
        View aviso = seccion.findViewById(R.id.bannerDemo);
        if (aviso == null) return;
        aviso.setVisibility(enDemo ? View.VISIBLE : View.GONE);
        seccion.findViewById(R.id.btnSalirDemo).setOnClickListener(v ->
                preguntarSalir(seccion.getContext(), null));
    }

    /**
     * Confirma la salida de la demo. Si el usuario acepta se apaga la demo y,
     * si se pasó, se ejecuta despues (por ejemplo, guardar su primer movimiento).
     */
    static void preguntarSalir(Context context, Runnable despues) {
        new MaterialAlertDialogBuilder(context)
                .setTitle("¿Empezar con tus datos?")
                .setMessage("Los datos de ejemplo desaparecerán y la app quedará vacía para que "
                        + "registres tus propios movimientos.")
                .setNegativeButton("Seguir en la demo", null)
                .setPositiveButton("Empezar", (d, w) -> {
                    Datos.setDemo(false);
                    if (despues != null) despues.run();
                })
                .show();
    }
}
