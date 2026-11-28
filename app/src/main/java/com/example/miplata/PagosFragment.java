package com.example.miplata;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Sección Pagos: pagos programados (arriendo, servicios, suscripciones).
 * Muestra lo que vence pronto, lo que viene más adelante, los movimientos con
 * fecha futura y lo ya pagado. Cada pago se puede marcar como pagado, editar
 * o eliminar.
 */
public class PagosFragment extends Fragment {

    private View vista;
    private LinearLayout historialContent;
    private Datos.Suscripcion suscripcion;
    /** Animación de las barras hasta que llegan los datos la primera vez. */
    private Cargando cargando;
    private boolean historialVisible = false;
    private boolean enDemo = false;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_pagos, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        cargando = new Cargando(view);
        cargando.mostrar();
        vista = view;
        historialContent = view.findViewById(R.id.historialContent);

        view.findViewById(R.id.btnNuevoRecordatorio).setOnClickListener(v -> nuevoPago());
        view.findViewById(R.id.toggleHistorial).setOnClickListener(v -> toggleHistorial());

        FrameLayout vacio = view.findViewById(R.id.vacioPagos);
        View contenidoVacio = Navegacion.crearVacio(vacio, R.drawable.ic_calendar_today,
                "Aún no tienes pagos programados",
                "Toca + arriba para agregar tu arriendo, servicios o suscripciones. "
                        + "Te avisaremos antes de que venzan.");
        contenidoVacio.setOnClickListener(v -> nuevoPago());
        vacio.addView(contenidoVacio);
    }

    @Override
    public void onStart() {
        super.onStart();
        suscripcion = Datos.escuchar(this::mostrar);
    }

    @Override
    public void onStop() {
        super.onStop();
        if (suscripcion != null) suscripcion.cancelar();
    }

    private void nuevoPago() {
        Context context = requireContext();
        // En la demo no se guarda nada: primero hay que salir de ella
        if (enDemo) {
            Demo.preguntarSalir(context, () -> startActivity(new Intent(context, NuevoPagoActivity.class)));
        } else {
            startActivity(new Intent(context, NuevoPagoActivity.class));
        }
    }

    private void mostrar(Datos.Estado estado) {
        cargando.ocultar();
        enDemo = estado.demo;
        Demo.configurarAviso(vista, estado.demo);

        List<Pago> vencenPronto = new ArrayList<>();
        List<Pago> proximos = new ArrayList<>();
        List<Pago> pagados = new ArrayList<>();
        long inicioMes = Fechas.inicioMes(0);
        for (Pago p : estado.pagos) {
            Pago.Estado e = p.estado();
            if (e == Pago.Estado.PAGADO) pagados.add(p);
            else if (e == Pago.Estado.PROXIMO) proximos.add(p);
            else vencenPronto.add(p);
            // Los que se repiten y ya se pagaron este mes también aparecen en Pagados
            if (p.seRepite() && p.ultimoPago != null && p.ultimoPago >= inicioMes) pagados.add(p);
        }

        boolean sinNada = estado.pagos.isEmpty() && estado.programados.isEmpty();
        vista.findViewById(R.id.contenidoPagos).setVisibility(sinNada ? View.GONE : View.VISIBLE);
        vista.findViewById(R.id.vacioPagos).setVisibility(sinNada ? View.VISIBLE : View.GONE);
        if (sinNada) return;

        mostrarResumen(estado.pagos);
        llenarSeccion(R.id.tituloVencen, R.id.vencenProntoContainer, vencenPronto);
        llenarSeccion(R.id.tituloProximos, R.id.proximasSemanasContainer, proximos);
        mostrarFuturos(estado.programados);

        llenar(historialContent, pagados, true);
        vista.findViewById(R.id.toggleHistorial).setVisibility(pagados.isEmpty() ? View.GONE : View.VISIBLE);
        if (pagados.isEmpty() && historialVisible) toggleHistorial();
        ((TextView) vista.findViewById(R.id.tvPagadosTitulo)).setText("Pagados (" + pagados.size() + ")");
    }

    /** Lo pendiente de este mes (incluye lo vencido) y cuántos vencen en los próximos días. */
    private void mostrarResumen(List<Pago> pagos) {
        long finMes = Fechas.inicioMes(1);
        long total = 0;
        int urgentes = 0;
        for (Pago p : pagos) {
            Pago.Estado e = p.estado();
            if (e == Pago.Estado.PAGADO) continue;
            if (p.vence < finMes) total += p.monto;
            if (e != Pago.Estado.PROXIMO) urgentes++;
        }
        ((TextView) vista.findViewById(R.id.tvResumenTitulo)).setText(
                "Por pagar en " + Fechas.mes(System.currentTimeMillis()));
        ((TextView) vista.findViewById(R.id.tvTotalPorPagar)).setText(Moneda.formatear(total));
        // Ámbar con "!" si hay algo pendiente; verde con chulo si todo está al día
        TextView tvUrgentes = vista.findViewById(R.id.tvUrgentes);
        ImageView ivUrgentes = vista.findViewById(R.id.ivUrgentes);
        int color = requireContext().getColor(urgentes == 0 ? R.color.income : R.color.warning);
        tvUrgentes.setTextColor(color);
        ivUrgentes.setColorFilter(color);
        ivUrgentes.setImageResource(urgentes == 0 ? R.drawable.ic_check_circle : R.drawable.ic_priority_high);
        tvUrgentes.setText(urgentes == 0 ? "Estás al día: nada vence en los próximos 7 días"
                : urgentes == 1 ? "1 pago vence pronto"
                : urgentes + " pagos vencen pronto");
    }

    private void llenarSeccion(int idTitulo, int idContenedor, List<Pago> pagos) {
        vista.findViewById(idTitulo).setVisibility(pagos.isEmpty() ? View.GONE : View.VISIBLE);
        llenar(vista.findViewById(idContenedor), pagos, false);
    }

    private void llenar(LinearLayout contenedor, List<Pago> pagos, boolean comoPagados) {
        contenedor.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Pago p : pagos) contenedor.addView(crearTarjeta(inflater, contenedor, p, comoPagados));
    }

    /** Los movimientos registrados con fecha futura desde el formulario de +. */
    private void mostrarFuturos(List<Movimiento> programados) {
        vista.findViewById(R.id.tituloFuturos).setVisibility(programados.isEmpty() ? View.GONE : View.VISIBLE);
        LinearLayout contenedor = vista.findViewById(R.id.futurosContainer);
        contenedor.setVisibility(programados.isEmpty() ? View.GONE : View.VISIBLE);
        contenedor.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Movimiento m : programados) contenedor.addView(m.crearFila(inflater, contenedor));
    }

    /**
     * Tarjeta de un pago. comoPagado = true la muestra en verde con la fecha en
     * que se pagó (para los que se repiten, aunque ya tengan una nueva fecha).
     */
    private View crearTarjeta(LayoutInflater inflater, LinearLayout padre, Pago p, boolean comoPagado) {
        Context context = requireContext();
        View card = inflater.inflate(R.layout.item_recordatorio, padre, false);
        Pago.Estado estado = comoPagado ? Pago.Estado.PAGADO : p.estado();

        ((ImageView) card.findViewById(R.id.ivIcono)).setImageResource(Categorias.buscar(p.categoria).icono);
        ((TextView) card.findViewById(R.id.tvNombre)).setText(p.nombre);
        ((TextView) card.findViewById(R.id.tvFecha)).setText(comoPagado && p.ultimoPago != null
                ? "Pagado el " + Fechas.diaMes(p.ultimoPago)
                : p.cuando() + (p.seRepite() ? " · " + p.nombreFrecuencia().toLowerCase(Fechas.CO) : ""));
        ((TextView) card.findViewById(R.id.tvMonto)).setText(Moneda.formatear(p.monto));

        TextView tvEstado = card.findViewById(R.id.tvEstado);
        tvEstado.setText(estado.etiqueta);
        tvEstado.setTextColor(context.getColor(estado.color));
        tvEstado.setBackgroundTintList(context.getColorStateList(estado.fondo));

        View btnPagar = card.findViewById(R.id.btnPagar);
        boolean pendiente = estado == Pago.Estado.VENCIDO || estado == Pago.Estado.POR_VENCER;
        btnPagar.setVisibility(pendiente ? View.VISIBLE : View.GONE);
        btnPagar.setOnClickListener(v -> confirmarPago(context, p, enDemo));

        card.setOnClickListener(v -> DetallePago.mostrar(context, p, enDemo));
        return card;
    }

    /** Pregunta antes de registrar el gasto. Lo usan la tarjeta y el detalle del pago. */
    static void confirmarPago(Context context, Pago p, boolean enDemo) {
        if (enDemo || p.id == null) {
            Toast.makeText(context, "Los pagos de ejemplo no se pueden marcar. Sal de la demo para usar los tuyos.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        String cuenta = p.cuenta.isEmpty() ? "" : " desde " + p.cuenta;
        String siguiente = p.seRepite()
                ? "\n\nEl próximo pago queda para el " + Fechas.diaMes(p.siguienteVence()) + "."
                : "";
        new MaterialAlertDialogBuilder(context)
                .setTitle("¿Ya pagaste " + p.nombre + "?")
                .setMessage("Se registrará un gasto de " + Moneda.formatear(p.monto) + " en "
                        + p.categoria + cuenta + "." + siguiente)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Sí, lo pagué", (d, w) -> {
                    Datos.marcarPagado(p);
                    Toast.makeText(context, "Pago registrado", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void toggleHistorial() {
        historialVisible = !historialVisible;
        historialContent.setVisibility(historialVisible ? View.VISIBLE : View.GONE);
        vista.findViewById(R.id.accordionIcon).setRotation(historialVisible ? 180f : 0f);
    }
}
