package com.example.miplata;

import android.app.Application;

import com.google.firebase.database.FirebaseDatabase;

/** Se ejecuta una vez al abrir la app, antes que cualquier pantalla. */
public class MiPlataApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Guarda una copia local de los datos: la app abre rápido, funciona sin
        // internet y sincroniza con Firebase cuando vuelve la conexión.
        // Tiene que llamarse antes de cualquier otro uso de la base de datos.
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
        // Modo claro/oscuro y moneda elegidos en Configuración
        Ajustes.cargar(this);
        // Revisión diaria de pagos por vencer (notificaciones)
        RecordatorioPagos.programar(this);
    }
}
