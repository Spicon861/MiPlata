package com.example.miplata;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.Nullable;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dónde ocurrió un movimiento, como la ubicación que guarda una foto del celular.
 *
 * Se toma una sola vez al registrar el movimiento (no se sigue al usuario) y se
 * traduce a un nombre corto como "Cra. 7 #32-16, Bogotá". Usa solo lo que trae
 * Android (LocationManager y Geocoder), sin servicios de Google; el mapa del
 * detalle es de OpenStreetMap.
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

    /** Una ubicación de hace menos de esto se usa tal cual, sin esperar al GPS. */
    private static final long RECIENTE_MS = 2 * 60 * 1000;

    /**
     * Pide la ubicación actual una sola vez. Llamar solo si tienePermiso().
     * Primero por red (rápido, unos metros de error) y, si no responde, por GPS.
     */
    @SuppressLint("MissingPermission")
    static void obtener(Context context, AlObtener alObtener) {
        LocationManager lm = context.getSystemService(LocationManager.class);
        List<String> proveedores = new ArrayList<>();
        for (String p : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            if (lm.isProviderEnabled(p)) proveedores.add(p);
        }
        if (proveedores.isEmpty()) { // ubicación del teléfono apagada
            alObtener.listo(null, null);
            return;
        }
        for (String p : proveedores) {
            Location ultima = lm.getLastKnownLocation(p);
            if (ultima != null && edadMs(ultima) < RECIENTE_MS) {
                alObtener.listo(ultima.getLatitude(), ultima.getLongitude());
                return;
            }
        }
        pedirActual(context, lm, proveedores, 0, alObtener);
    }

    @SuppressLint("MissingPermission")
    private static void pedirActual(Context context, LocationManager lm, List<String> proveedores,
                                    int indice, AlObtener alObtener) {
        if (indice >= proveedores.size()) {
            alObtener.listo(null, null);
            return;
        }
        lm.getCurrentLocation(proveedores.get(indice), new CancellationSignal(),
                context.getMainExecutor(), ubicacion -> {
                    if (ubicacion != null) alObtener.listo(ubicacion.getLatitude(), ubicacion.getLongitude());
                    else pedirActual(context, lm, proveedores, indice + 1, alObtener);
                });
    }

    private static long edadMs(Location l) {
        return (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1_000_000;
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

    /**
     * Prepara OpenStreetMap (osmdroid) antes de dibujar un mapa: se identifica
     * con el nombre de la app, como pide su política de uso, y guarda los mapas
     * descargados en la caché de la app (no pide permiso de almacenamiento).
     */
    static void prepararMapa(Context context) {
        IConfigurationProvider config = Configuration.getInstance();
        // OpenStreetMap bloquea (error 403) las apps que no se identifican con un
        // nombre propio; "com.example…" o el valor por defecto de osmdroid no sirven
        config.setUserAgentValue("MiPlata/1.0 (Android; +https://github.com/Spicon861/MiPlata)");
        File base = new File(context.getCacheDir(), "osmdroid");
        config.setOsmdroidBasePath(base);
        config.setOsmdroidTileCache(new File(base, "tiles"));
    }

    /**
     * Abre el punto en la app de mapas que tenga el teléfono (la que el usuario
     * elija); si no hay ninguna, lo muestra en OpenStreetMap en el navegador.
     */
    static void abrirEnMapas(Context context, double lat, double lng) {
        String punto = String.format(Locale.ROOT, "%.6f,%.6f", lat, lng);
        Intent mapa = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + punto + "?q=" + punto));
        try {
            context.startActivity(Intent.createChooser(mapa, "Abrir con"));
        } catch (ActivityNotFoundException sinApp) {
            String web = String.format(Locale.ROOT,
                    "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=17/%.6f/%.6f", lat, lng, lat, lng);
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(web)));
        }
    }
}
