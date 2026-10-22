package com.example.miplata;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.FirebaseDatabase;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Revisa una vez al día (por la mañana) los pagos programados y avisa con una
 * notificación de los que vencen hoy o mañana, o que ya vencieron.
 * Android decide la hora exacta para cuidar la batería.
 */
public class RecordatorioPagos extends Worker {

    private static final String CANAL = "pagos";
    private static final String TRABAJO = "recordatorio_pagos";
    private static final int ID_NOTIFICACION = 1;
    private static final int HORA_AVISO = 8;

    public RecordatorioPagos(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    /** Crea el canal de notificaciones y programa la revisión diaria. Lo llama MiPlataApp. */
    static void programar(Context context) {
        NotificationChannel canal = new NotificationChannel(CANAL, "Pagos programados",
                NotificationManager.IMPORTANCE_DEFAULT);
        canal.setDescription("Avisos de pagos que vencen hoy o mañana");
        context.getSystemService(NotificationManager.class).createNotificationChannel(canal);

        PeriodicWorkRequest diario = new PeriodicWorkRequest.Builder(RecordatorioPagos.class, 1, TimeUnit.DAYS)
                .setInitialDelay(minutosHastaLaManana(), TimeUnit.MINUTES)
                .build();
        // KEEP: si ya estaba programado no se reinicia cada vez que se abre la app
        WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(TRABAJO, ExistingPeriodicWorkPolicy.KEEP, diario);
    }

    private static long minutosHastaLaManana() {
        Calendar ahora = Fechas.ahora();
        Calendar aviso = Fechas.ahora();
        aviso.set(Calendar.HOUR_OF_DAY, HORA_AVISO);
        aviso.set(Calendar.MINUTE, 0);
        if (!aviso.after(ahora)) aviso.add(Calendar.DAY_OF_MONTH, 1);
        return (aviso.getTimeInMillis() - ahora.getTimeInMillis()) / 60_000;
    }

    @NonNull
    @Override
    public Result doWork() {
        FirebaseUser usuario = Sesion.usuario();
        if (usuario == null) return Result.success(); // sin sesión no hay nada que avisar
        try {
            DataSnapshot datos = Tasks.await(FirebaseDatabase.getInstance()
                    .getReference("usuarios").child(usuario.getUid()).get(), 30, TimeUnit.SECONDS);
            Boolean demo = datos.child("perfil").child("demo").getValue(Boolean.class);
            if (demo == null || demo) return Result.success(); // los pagos de ejemplo no avisan

            List<Pago> urgentes = new ArrayList<>();
            for (DataSnapshot s : datos.child("pagos").getChildren()) {
                Pago p = Pago.desde(s);
                if (p != null && !p.pagado && p.diasPara() <= 1) urgentes.add(p);
            }
            if (!urgentes.isEmpty()) avisar(urgentes);
            return Result.success();
        } catch (Exception e) {
            return Result.retry(); // sin conexión: Android lo intenta de nuevo más tarde
        }
    }

    private void avisar(List<Pago> urgentes) {
        Context context = getApplicationContext();
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;

        String titulo;
        String texto;
        if (urgentes.size() == 1) {
            Pago p = urgentes.get(0);
            int dias = p.diasPara();
            titulo = p.nombre + (dias == 0 ? " vence hoy" : dias == 1 ? " vence mañana" : " está vencido");
            texto = Moneda.formatear(p.monto) + " · Toca para marcarlo como pagado";
        } else {
            long total = 0;
            for (Pago p : urgentes) total += p.monto;
            titulo = "Tienes " + urgentes.size() + " pagos por vencer";
            texto = Moneda.formatear(total) + " entre hoy y mañana, o ya vencidos";
        }

        // Al tocarla se abre la app directo en Pagos
        Intent abrir = new Intent(context, MainActivity.class)
                .putExtra(PrincipalActivity.EXTRA_ABRIR_PAGOS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent alTocar = PendingIntent.getActivity(context, 0, abrir,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationManagerCompat.from(context).notify(ID_NOTIFICACION,
                new NotificationCompat.Builder(context, CANAL)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(titulo)
                        .setContentText(texto)
                        .setContentIntent(alTocar)
                        .setAutoCancel(true)
                        .build());
    }
}
