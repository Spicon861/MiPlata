package com.example.miplata;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Acceso a los datos del usuario en Firebase (usuarios/{uid}).
 *
 * Las pantallas no leen Firebase directamente: llaman a escuchar() y reciben
 * un Estado cada vez que algo cambia. Si el usuario está en modo demo, el
 * Estado trae los datos de ejemplo de Demo en lugar de los suyos.
 */
final class Datos {

    /** Lo que las pantallas necesitan para dibujarse. */
    static final class Estado {
        final boolean demo;
        /**
         * Los que ya ocurrieron, del más reciente al más antiguo. Son los que
         * cuentan para el balance, los totales y los gráficos.
         */
        final List<Movimiento> movimientos;
        /** Los que tienen fecha futura, del más próximo al más lejano. No cuentan en los totales. */
        final List<Movimiento> programados;
        /** Pagos programados (recordatorios), del que vence primero al último. */
        final List<Pago> pagos;

        Estado(boolean demo, List<Movimiento> todos, List<Pago> pagos) {
            this.demo = demo;
            this.pagos = pagos;
            this.movimientos = new ArrayList<>();
            this.programados = new ArrayList<>();
            for (Movimiento m : todos) {
                if (m.esProgramado()) programados.add(0, m);
                else movimientos.add(m);
            }
        }
    }

    interface Oyente {
        void alCambiar(Estado estado);
    }

    /** Devuelto por escuchar(); hay que cancelarlo en onStop(). */
    static final class Suscripcion {
        private final DatabaseReference ref;
        private final ValueEventListener listener;

        private Suscripcion(DatabaseReference ref, ValueEventListener listener) {
            this.ref = ref;
            this.listener = listener;
        }

        void cancelar() {
            ref.removeEventListener(listener);
        }
    }

    private Datos() {}

    private static DatabaseReference usuario() {
        FirebaseUser u = Sesion.usuario();
        if (u == null) throw new IllegalStateException("No hay sesión iniciada");
        return FirebaseDatabase.getInstance().getReference("usuarios").child(u.getUid());
    }

    /** Escucha los datos del usuario en vivo. Llamar en onStart(). */
    static Suscripcion escuchar(Oyente oyente) {
        DatabaseReference ref = usuario();
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snap) {
                // Si "demo" no existe (cuenta nueva o antigua), se empieza en demo
                Boolean demo = snap.child("perfil").child("demo").getValue(Boolean.class);
                boolean enDemo = demo == null || demo;
                leerCategorias(snap.child("categorias"));
                oyente.alCambiar(new Estado(enDemo,
                        enDemo ? Demo.movimientos() : leerMovimientos(snap.child("movimientos")),
                        enDemo ? Demo.pagos() : leerPagos(snap.child("pagos"))));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Sin permiso o sin conexión: se muestra la app vacía en vez de cerrarse
                oyente.alCambiar(new Estado(false, new ArrayList<>(), new ArrayList<>()));
            }
        };
        ref.addValueEventListener(listener);
        return new Suscripcion(ref, listener);
    }

    private static List<Movimiento> leerMovimientos(DataSnapshot nodo) {
        List<Movimiento> lista = new ArrayList<>();
        for (DataSnapshot m : nodo.getChildren()) {
            Long monto = m.child("monto").getValue(Long.class);
            Long fecha = m.child("fecha").getValue(Long.class);
            if (monto == null || fecha == null) continue; // registro incompleto
            Movimiento mov = new Movimiento(monto,
                    m.child("categoria").getValue(String.class),
                    m.child("cuenta").getValue(String.class),
                    m.child("nota").getValue(String.class),
                    fecha,
                    m.child("lat").getValue(Double.class),
                    m.child("lng").getValue(Double.class),
                    m.child("lugar").getValue(String.class));
            mov.id = m.getKey();
            lista.add(mov);
        }
        ordenar(lista);
        return lista;
    }

    private static List<Pago> leerPagos(DataSnapshot nodo) {
        List<Pago> lista = new ArrayList<>();
        for (DataSnapshot s : nodo.getChildren()) {
            Pago p = Pago.desde(s);
            if (p != null) lista.add(p);
        }
        Collections.sort(lista, (a, b) -> Long.compare(a.vence, b.vence));
        return lista;
    }

    /** Las categorías creadas por el usuario quedan disponibles en toda la app (Categorias.buscar). */
    private static void leerCategorias(DataSnapshot nodo) {
        List<Categorias.Categoria> gastos = new ArrayList<>();
        List<Categorias.Categoria> ingresos = new ArrayList<>();
        for (DataSnapshot s : nodo.getChildren()) {
            boolean gasto = !"ingreso".equals(s.child("tipo").getValue(String.class));
            Categorias.Categoria c = Categorias.desde(s, gasto);
            if (c != null) (gasto ? gastos : ingresos).add(c);
        }
        Categorias.usarPropias(gastos, ingresos);
    }

    static void ordenar(List<Movimiento> lista) {
        Collections.sort(lista, (a, b) -> Long.compare(b.fecha, a.fecha));
    }

    /** Guarda un movimiento real del usuario. */
    static void guardarMovimiento(Movimiento m) {
        usuario().child("movimientos").push().setValue(m.aMapa());
    }

    /** Reemplaza un movimiento existente con los datos editados. */
    static void actualizarMovimiento(String id, Movimiento m) {
        usuario().child("movimientos").child(id).setValue(m.aMapa());
    }

    static void eliminarMovimiento(String id) {
        usuario().child("movimientos").child(id).removeValue();
    }

    /** Crea un pago programado o, si ya tiene id, lo reemplaza con los datos editados. */
    static void guardarPago(Pago p) {
        DatabaseReference pagos = usuario().child("pagos");
        (p.id == null ? pagos.push() : pagos.child(p.id)).setValue(p.aMapa());
    }

    static void eliminarPago(String id) {
        usuario().child("pagos").child(id).removeValue();
    }

    /**
     * Registra el gasto del pago y lo pasa a la siguiente fecha (o a Pagados si
     * era de una vez). Las dos cosas se guardan juntas: o se hacen ambas o ninguna.
     */
    static void marcarPagado(Pago p) {
        if (p.id == null) return;
        long ahora = System.currentTimeMillis();
        DatabaseReference ref = usuario();
        String idMovimiento = ref.child("movimientos").push().getKey();
        Map<String, Object> cambios = new HashMap<>();
        cambios.put("movimientos/" + idMovimiento, p.comoMovimiento(ahora).aMapa());
        cambios.put("pagos/" + p.id, p.despuesDePagar(ahora).aMapa());
        ref.updateChildren(cambios);
    }

    static void guardarCategoria(String nombre, String claveIcono, boolean gasto) {
        usuario().child("categorias").push().setValue(Categorias.aMapa(nombre, claveIcono, gasto));
    }

    static void eliminarCategoria(String id) {
        usuario().child("categorias").child(id).removeValue();
    }

    /** Activa o desactiva el modo demo. Los datos reales no se tocan. */
    static void setDemo(boolean demo) {
        usuario().child("perfil").child("demo").setValue(demo);
    }
}
