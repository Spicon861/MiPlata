package com.example.miplata;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Dónde ocurrió un movimiento, como la ubicación que guarda una foto del celular.
 *
 * Se toma una sola vez al registrar el movimiento (no se sigue al usuario) y se
 * traduce a un nombre corto como "Cra. 7 #32-16, Bogotá".
 */
final class Ubicacion {

    static final String[] PERMISOS = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
    };

    interface AlObtener {
        /** lat/lng son null si no se pudo obtener la ubicación. */
        void listo(@Nullable Double lat, @Nullable Double lng);
    }

    interface AlNombrar {
        /** "" si no se encontró un nombre para el lugar. */
        void listo(String lugar);
    }

    private Ubicacion() {}

    /** true si el usuario dio permiso de ubicación (precisa o aproximada). */
    static boolean tienePermiso(Context context) {
        for (String p : PERMISOS) {
            if (context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return true;
        }
        return false;
    }

    /** Pide la ubicación actual una sola vez. Llamar solo si tienePermiso(). */
    @SuppressLint("MissingPermission")
    static void obtener(Context context, AlObtener alObtener) {
        LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        new CancellationTokenSource().getToken())
                .addOnCompleteListener(tarea -> {
                    if (tarea.isSuccessful() && tarea.getResult() != null) {
                        alObtener.listo(tarea.getResult().getLatitude(), tarea.getResult().getLongitude());
                    } else {
                        alObtener.listo(null, null);
                    }
                });
    }

    /** Busca el nombre del lugar (dirección y ciudad). Responde en el hilo principal. */
    static void nombrar(Context context, double lat, double lng, AlNombrar alNombrar) {
        Handler principal = new Handler(Looper.getMainLooper());
        if (!Geocoder.isPresent()) {
            alNombrar.listo("");
            return;
        }
        new Geocoder(context, Fechas.CO).getFromLocation(lat, lng, 1, new Geocoder.GeocodeListener() {
            @Override
            public void onGeocode(List<Address> direcciones) {
                String lugar = direcciones.isEmpty() ? "" : nombreCorto(direcciones.get(0));
                principal.post(() -> alNombrar.listo(lugar));
            }

            @Override
            public void onError(@Nullable String mensaje) {
                principal.post(() -> alNombrar.listo(""));
            }
        });
    }

    /** "Cra. 7 #32-16, Bogotá" en vez de la dirección completa con país y código postal. */
    private static String nombreCorto(Address a) {
        List<String> partes = new ArrayList<>();
        if (a.getThoroughfare() != null) {
            partes.add(a.getSubThoroughfare() == null
                    ? a.getThoroughfare()
                    // En Colombia el número ya puede venir como "# 17-24"
                    : a.getThoroughfare() + " #" + a.getSubThoroughfare().replaceFirst("^[#\\s]+", ""));
        } else if (a.getSubLocality() != null) {
            partes.add(a.getSubLocality());
        }
        String ciudad = a.getLocality() != null ? a.getLocality() : a.getSubAdminArea();
        if (ciudad != null) partes.add(ciudad);
        if (partes.isEmpty() && a.getAddressLine(0) != null) return a.getAddressLine(0);
        return String.join(", ", partes);
    }

    /** true si la app tiene clave de Google Maps para dibujar mapas. */
    static boolean hayClaveMaps(Context context) {
        try {
            ApplicationInfo info = context.getPackageManager().getApplicationInfo(
                    context.getPackageName(), PackageManager.GET_META_DATA);
            Bundle meta = info.metaData;
            String clave = meta == null ? null : meta.getString("com.google.android.geo.API_KEY");
            return clave != null && !clave.trim().isEmpty();
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Abre el punto en la app de Google Maps, o en el navegador si no está instalada. */
    static void abrirEnMapas(Context context, double lat, double lng) {
        Uri uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + lat + "," + lng);
        context.startActivity(new Intent(Intent.ACTION_VIEW, uri));
    }
}
