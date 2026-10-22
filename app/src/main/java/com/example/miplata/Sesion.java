package com.example.miplata;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;

/** Todo lo relacionado con la cuenta del usuario (Firebase Authentication). */
final class Sesion {

    private static final String PREFS = "sesion";
    private static final String RECORDAR = "recordar";

    private Sesion() {}

    static FirebaseAuth auth() {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        auth.setLanguageCode("es"); // correos de Firebase (recuperar clave) en español
        return auth;
    }

    @Nullable
    static FirebaseUser usuario() {
        return auth().getCurrentUser();
    }

    /** Primer nombre del usuario para el saludo, o "" si no tiene nombre. */
    static String primerNombre() {
        FirebaseUser u = usuario();
        if (u == null || u.getDisplayName() == null || u.getDisplayName().trim().isEmpty()) return "";
        return u.getDisplayName().trim().split("\\s+")[0];
    }

    /**
     * Las pantallas internas llaman esto al iniciar. Si no hay sesión, manda al
     * login y devuelve false para que la pantalla no siga cargando.
     */
    static boolean requerir(Activity activity) {
        if (usuario() != null) return true;
        irAlLogin(activity);
        return false;
    }

    static void cerrar(Activity activity) {
        auth().signOut();
        irAlLogin(activity);
    }

    private static void irAlLogin(Activity activity) {
        Intent intent = new Intent(activity, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }

    /** Guarda si el usuario marcó "Recordarme" al iniciar sesión. */
    static void setRecordar(Context context, boolean recordar) {
        prefs(context).edit().putBoolean(RECORDAR, recordar).apply();
    }

    static boolean getRecordar(Context context) {
        return prefs(context).getBoolean(RECORDAR, true);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Traduce los errores de Firebase a mensajes claros en español. */
    static String mensajeError(@Nullable Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return "Sin conexión a internet. Revisa tu red e intenta de nuevo.";
        }
        if (e instanceof FirebaseTooManyRequestsException) {
            return "Demasiados intentos. Espera un momento e intenta de nuevo.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "Ya existe una cuenta con ese correo.";
        }
        if (e instanceof FirebaseAuthWeakPasswordException) {
            return "La contraseña es muy débil. Usa al menos 6 caracteres.";
        }
        if (e instanceof FirebaseAuthInvalidUserException
                || e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Correo o contraseña incorrectos.";
        }
        return "Algo salió mal. Intenta de nuevo.";
    }
}
