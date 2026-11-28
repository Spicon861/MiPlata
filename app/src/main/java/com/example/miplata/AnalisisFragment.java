package com.example.miplata;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sección Análisis: gastos por categoría, presupuesto, meta y movimientos del periodo. */
public class AnalisisFragment extends Fragment {

    private static final int SEMANA = 0, MES = 1, ANIO = 2;
    private static final int MAX_MOVIMIENTOS = 10;

    // Presupuesto y meta de la demo (aún no se pueden configurar en la app)
    private static final long DEMO_PRESUPUESTO = 2_000_000;
    private static final long DEMO_META_AHORRADO = 2_040_000;
    private static final long DEMO_META_TOTAL = 3_000_000;

    private Datos.Suscripcion suscripcion;
    /** Animación de las barras hasta que llegan los datos la primera vez. */
    private Cargando cargando;
    private Datos.Estado estado;
    private int periodo = MES;

    private View vista;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_analisis, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        cargando = new Cargando(view);
        cargando.mostrar();
        vista = view;
        view.findViewById(R.id.btnExportar).setOnClickListener(v -> Toast.makeText(requireContext(),
                "Disponible en una próxima versión", Toast.LENGTH_SHORT).show());

        Navegacion.crearChips(view.findViewById(R.id.periodTabsContainer),
                new String[]{"Semana", "Mes", "Año"}, MES, posicion -> {
                    periodo = posicion;
                    if (estado != null) mostrar(estado);
                });

        setupDonutChart();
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

    private long inicioPeriodo() {
        if (periodo == SEMANA) return Fechas.inicioSemana();
        if (periodo == ANIO) return Fechas.inicioAnio();
        return Fechas.inicioMes(0);
    }

    private void mostrar(Datos.Estado estado) {
        cargando.ocultar();
        this.estado = estado;
        Demo.configurarAviso(vista, estado.demo);

        long desde = inicioPeriodo();
        List<Movimiento> delPeriodo = new ArrayList<>();
        for (Movimiento m : estado.movimientos) {
            if (m.fecha >= desde) delPeriodo.add(m);
        }

        mostrarCategorias(delPeriodo);
        mostrarMovimientos(delPeriodo);

        // Presupuesto y meta: solo en la demo, hasta que se puedan configurar
        vista.findViewById(R.id.cardPresupuesto).setVisibility(estado.demo ? View.VISIBLE : View.GONE);
        vista.findViewById(R.id.cardMeta).setVisibility(estado.demo ? View.VISIBLE : View.GONE);
        if (estado.demo) {
            mostrarPresupuesto(estado.movimientos);
            mostrarMeta();
        }
    }

    private void setupDonutChart() {
        PieChart chart = vista.findViewById(R.id.donutChart);
        chart.setDrawHoleEnabled(true);
        chart.setHoleRadius(70f);
        chart.setTransparentCircleRadius(0f);
        chart.setHoleColor(Color.TRANSPARENT);
        chart.setDrawEntryLabels(false);
        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.setRotationEnabled(false);
        chart.setTouchEnabled(false);
        chart.setCenterTextSize(16f * Navegacion.escalaTexto(requireContext()));
        chart.setCenterTextColor(requireContext().getColor(R.color.expense));
    }

    /** Suma los gastos por categoría y dibuja la dona y su leyenda. */
    private void mostrarCategorias(List<Movimiento> delPeriodo) {
        Map<String, Long> porCategoria = new LinkedHashMap<>();
        long total = 0;
        for (Movimiento m : delPeriodo) {
            if (!m.esGasto()) continue;
            Long actual = porCategoria.get(m.categoria);
            porCategoria.put(m.categoria, (actual == null ? 0 : actual) - m.monto);
            total -= m.monto;
        }

        PieChart chart = vista.findViewById(R.id.donutChart);
        LinearLayout leyenda = vista.findViewById(R.id.legendContainer);
        leyenda.removeAllViews();
        boolean sinGastos = total == 0;
        vista.findViewById(R.id.tvSinGastos).setVisibility(sinGastos ? View.VISIBLE : View.GONE);
        chart.setVisibility(sinGastos ? View.GONE : View.VISIBLE);
        if (sinGastos) return;

        // Orden: de la categoría con más gasto a la de menos
        List<Map.Entry<String, Long>> orden = new ArrayList<>(porCategoria.entrySet());
        orden.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));

        ArrayList<PieEntry> entries = new ArrayList<>();
        ArrayList<Integer> colors = new ArrayList<>();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Map.Entry<String, Long> e : orden) {
            @ColorRes int color = Categorias.buscar(e.getKey()).color;
            entries.add(new PieEntry(e.getValue()));
            colors.add(requireContext().getColor(color));

            View fila = inflater.inflate(R.layout.item_leyenda, leyenda, false);
            fila.findViewById(R.id.vColor).setBackgroundTintList(requireContext().getColorStateList(color));
            ((TextView) fila.findViewById(R.id.tvNombre)).setText(e.getKey());
            ((TextView) fila.findViewById(R.id.tvPorcentaje)).setText(Math.round(e.getValue() * 100.0 / total) + "%");
            ((TextView) fila.findViewById(R.id.tvMonto)).setText(Moneda.formatear(e.getValue()));
            leyenda.addView(fila);
        }

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setDrawValues(false);
        dataSet.setSliceSpace(2f);
        chart.setData(new PieData(dataSet));
        chart.setCenterText("Total gastos\n" + Moneda.formatear(total));
        // Lo que dice el lector de pantalla: total y cada categoría con su porcentaje
        StringBuilder descripcion = new StringBuilder("Gráfico de gastos por categoría. Total "
                + Moneda.formatear(total) + ". ");
        for (Map.Entry<String, Long> e : orden) {
            descripcion.append(e.getKey()).append(": ").append(Math.round(e.getValue() * 100.0 / total))
                    .append(" por ciento, ").append(Moneda.formatear(e.getValue())).append(". ");
        }
        chart.setContentDescription(descripcion);
        chart.invalidate();
    }

    private void mostrarMovimientos(List<Movimiento> delPeriodo) {
        LinearLayout contenedor = vista.findViewById(R.id.ledgerContainer);
        contenedor.removeAllViews();
        if (delPeriodo.isEmpty()) {
            contenedor.addView(Navegacion.crearVacio(contenedor, R.drawable.ic_receipt_long,
                    "Sin movimientos en este periodo", "Toca + abajo para registrar uno."));
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < Math.min(MAX_MOVIMIENTOS, delPeriodo.size()); i++) {
            contenedor.addView(delPeriodo.get(i).crearFila(inflater, contenedor));
        }
    }

    /** Verde = vas bien (< 80 %), ámbar = cerca del límite, rojo = te pasaste. */
    private void mostrarPresupuesto(List<Movimiento> movimientos) {
        long gastado = 0;
        long inicioMes = Fechas.inicioMes(0);
        for (Movimiento m : movimientos) {
            if (m.esGasto() && m.fecha >= inicioMes) gastado -= m.monto;
        }
        int porcentaje = (int) (gastado * 100 / DEMO_PRESUPUESTO);

        @ColorRes int color, fondo;
        String estadoTexto;
        if (porcentaje < 80) {
            color = R.color.income; fondo = R.color.income_container; estadoTexto = "✓ Vas bien";
        } else if (porcentaje <= 100) {
            color = R.color.warning; fondo = R.color.warning_container; estadoTexto = "! Cerca del límite";
        } else {
            color = R.color.expense; fondo = R.color.expense_container; estadoTexto = "✕ Te pasaste";
        }

        TextView tvEstado = vista.findViewById(R.id.tvEstadoPresupuesto);
        tvEstado.setText(estadoTexto);
        tvEstado.setTextColor(requireContext().getColor(color));
        tvEstado.setBackgroundTintList(requireContext().getColorStateList(fondo));

        ((TextView) vista.findViewById(R.id.tvPresupuesto)).setText(
                Moneda.formatear(gastado) + " de " + Moneda.formatear(DEMO_PRESUPUESTO));

        ProgressBar pb = vista.findViewById(R.id.pbPresupuesto);
        pb.setProgress(Math.min(porcentaje, 100));
        pb.setProgressTintList(ColorStateList.valueOf(requireContext().getColor(color)));

        Calendar hoy = Fechas.ahora();
        int diasRestantes = hoy.getActualMaximum(Calendar.DAY_OF_MONTH) - hoy.get(Calendar.DAY_OF_MONTH);
        ((TextView) vista.findViewById(R.id.tvPresupuestoRestante)).setText(
                "Quedan " + Moneda.formatear(Math.max(0, DEMO_PRESUPUESTO - gastado))
                        + " · " + diasRestantes + " días");
    }

    private void mostrarMeta() {
        int porcentaje = (int) (DEMO_META_AHORRADO * 100 / DEMO_META_TOTAL);
        ((TextView) vista.findViewById(R.id.tvMeta)).setText(
                Moneda.formatear(DEMO_META_AHORRADO) + " de " + Moneda.formatear(DEMO_META_TOTAL));
        ((TextView) vista.findViewById(R.id.tvMetaPorcentaje)).setText(porcentaje + "%");
        ((ProgressBar) vista.findViewById(R.id.pbMeta)).setProgress(porcentaje);
    }
}
