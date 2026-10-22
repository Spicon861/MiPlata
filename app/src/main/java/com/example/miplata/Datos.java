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
import java.util.List;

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

        Estado(boolean demo, List<Movimiento> todos) {
            this.demo = demo;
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
                oyente.alCambiar(new Estado(enDemo,
                        enDemo ? Demo.movimientos() : leerMovimientos(snap.child("movimientos"))));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Sin permiso o sin conexión: se muestra la app vacía en vez de cerrarse
                oyente.alCambiar(new Estado(false, new ArrayList<>()));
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

    /** Activa o desactiva el modo demo. Los datos reales no se tocan. */
    static void setDemo(boolean demo) {
        usuario().child("perfil").child("demo").setValue(demo);
    }
}
