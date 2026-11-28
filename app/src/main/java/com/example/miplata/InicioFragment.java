package com.example.miplata;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.ValueFormatter;

import java.util.ArrayList;
import java.util.List;

/** Sección Inicio: balance, ingresos/gastos del mes, gráfico semanal y recientes. */
public class InicioFragment extends Fragment {

    private View vista;
    private boolean balanceVisible = true;
    private Datos.Suscripcion suscripcion;
    /** Animación de las barras hasta que llegan los datos la primera vez. */
    private Cargando cargando;
    private long balance, ingresosMes, gastosMes, gastosSemana, gastosSemanaPasada;
    /** Gasto de cada día de esta semana (lunes = 0), para el gráfico y su descripción hablada. */
    private float[] gastosPorDiaSemana = new float[7];

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_inicio, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        cargando = new Cargando(view);
        cargando.mostrar();
        vista = view;
        setupEncabezado();
        setupChart();
    }

    @Override
    public void onStart() {
        super.onStart();
        mostrarSaludo();
        suscripcion = Datos.escuchar(this::mostrar);
    }

    @Override
    public void onStop() {
        super.onStop();
        if (suscripcion != null) suscripcion.cancelar();
    }

    private PrincipalActivity principal() {
        return (PrincipalActivity) requireActivity();
    }

    /** Saludo y mes. Se llama en cada onStart por si el usuario cambió su nombre en Configuración. */
    private void mostrarSaludo() {
        String nombre = Sesion.primerNombre();
        ((TextView) vista.findViewById(R.id.tvSaludo)).setText(
                nombre.isEmpty() ? "¡Hola!" : "¡Hola, " + nombre + "!");
        ((TextView) vista.findViewById(R.id.tvMes)).setText(Fechas.mesAnio(System.currentTimeMillis()));
    }

    private void setupEncabezado() {
        vista.findViewById(R.id.btnConfiguracion).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ConfiguracionActivity.class)));

        ImageButton btnOcultar = vista.findViewById(R.id.btnOcultarBalance);
        btnOcultar.setOnClickListener(v -> {
            balanceVisible = !balanceVisible;
            btnOcultar.setImageResource(balanceVisible ? R.drawable.ic_visibility : R.drawable.ic_visibility_off);
            btnOcultar.setContentDescription(balanceVisible ? "Ocultar balance" : "Mostrar balance");
            mostrarMontos();
        });

        vista.findViewById(R.id.btnNotificaciones).setOnClickListener(v -> principal().irA(R.id.nav_recordatorios));
        vista.findViewById(R.id.btnVerTodos).setOnClickListener(v -> principal().irA(R.id.nav_historial));
    }

    /** Se llama cada vez que cambian los datos del usuario (o entra/sale de la demo). */
    private void mostrar(Datos.Estado estado) {
        cargando.ocultar();
        Demo.configurarAviso(vista, estado.demo);

        long inicioMes = Fechas.inicioMes(0);
        long inicioSemana = Fechas.inicioSemana();
        long inicioSemanaPasada = inicioSemana - 7 * 24L * 60 * 60 * 1000;
        float[] gastosPorDia = new float[7];
        balance = 0;
        ingresosMes = 0;
        gastosMes = 0;
        gastosSemana = 0;
        gastosSemanaPasada = 0;

        for (Movimiento m : estado.movimientos) {
            balance += m.monto;
            if (m.fecha >= inicioMes) {
                if (m.esGasto()) gastosMes += m.monto;
                else ingresosMes += m.monto;
            }
            if (m.esGasto() && m.fecha >= inicioSemana) {
                gastosPorDia[Fechas.diaSemana(m.fecha)] += -m.monto;
                gastosSemana -= m.monto;
            } else if (m.esGasto() && m.fecha >= inicioSemanaPasada) {
                gastosSemanaPasada -= m.monto;
            }
        }

        mostrarMontos();
        mostrarAvisoPagos(estado.pagos);
        mostrarGrafico(gastosPorDia);
        mostrarRecientes(estado.movimientos);
    }

    /** Número sobre la campana: pagos vencidos o que vencen en los próximos días. */
    private void mostrarAvisoPagos(List<Pago> pagos) {
        int urgentes = 0;
        for (Pago p : pagos) {
            Pago.Estado e = p.estado();
            if (e == Pago.Estado.VENCIDO || e == Pago.Estado.POR_VENCER) urgentes++;
        }
        TextView badge = vista.findViewById(R.id.tvBadgePagos);
        badge.setVisibility(urgentes == 0 ? View.GONE : View.VISIBLE);
        badge.setText(urgentes > 9 ? "9+" : String.valueOf(urgentes));
        vista.findViewById(R.id.btnNotificaciones).setContentDescription(urgentes == 0
                ? "Pagos programados"
                : "Pagos programados, " + urgentes + " por vencer");
    }

    private void mostrarMontos() {
        TextView tvBalance = vista.findViewById(R.id.tvBalance);
        TextView tvIngresos = vista.findViewById(R.id.tvIngresos);
        TextView tvGastos = vista.findViewById(R.id.tvGastos);
        TextView tvTotalSemana = vista.findViewById(R.id.tvTotalSemana);
        TextView tvComparacion = vista.findViewById(R.id.tvComparacionSemana);
        if (balanceVisible) {
            tvBalance.setText((balance < 0 ? "-" : "") + Moneda.formatear(balance));
            tvIngresos.setText(Moneda.conSigno(ingresosMes));
            tvGastos.setText(Moneda.conSigno(gastosMes));
            tvTotalSemana.setText(Moneda.formatear(gastosSemana));
            tvComparacion.setText(gastosSemanaPasada == 0
                    ? "La semana pasada no registraste gastos"
                    : "Semana pasada: " + Moneda.formatear(gastosSemanaPasada));
        } else {
            tvBalance.setText(Moneda.simbolo() + " ••••••");
            tvIngresos.setText("••••");
            tvGastos.setText("••••");
            tvTotalSemana.setText(Moneda.simbolo() + " ••••");
            tvComparacion.setText("Semana pasada: ••••");
        }
        // Los valores sobre las barras también se ocultan
        BarChart chart = vista.findViewById(R.id.weeklyBarChart);
        if (chart.getData() != null) {
            chart.getData().setDrawValues(balanceVisible);
            chart.setContentDescription(describirSemana(gastosPorDiaSemana,
                    Fechas.diaSemana(System.currentTimeMillis())));
            chart.invalidate();
        }
    }

    private void mostrarRecientes(List<Movimiento> movimientos) {
        LinearLayout contenedor = vista.findViewById(R.id.contenedorRecientes);
        contenedor.removeAllViews();
        if (movimientos.isEmpty()) {
            contenedor.addView(Navegacion.crearVacio(contenedor, R.drawable.ic_receipt_long,
                    "Aún no tienes movimientos", "Toca el botón + verde para registrar el primero."));
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < Math.min(3, movimientos.size()); i++) {
            contenedor.addView(movimientos.get(i).crearFila(inflater, contenedor));
        }
    }

    private void setupChart() {
        BarChart chart = vista.findViewById(R.id.weeklyBarChart);
        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.getAxisRight().setEnabled(false);
        chart.getAxisLeft().setEnabled(false);
        chart.getAxisLeft().setAxisMinimum(0f);
        chart.setDrawGridBackground(false);
        chart.setTouchEnabled(false);
        chart.setNoDataText("");
        // Espacio para los montos encima de las barras y para los días abajo
        chart.setExtraTopOffset(8f);
        chart.setExtraBottomOffset(8f);
        chart.setFitBars(true);

        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setDrawAxisLine(false);
        xAxis.setGranularity(1f);
        xAxis.setTextSize(12f * Navegacion.escalaTexto(requireContext()));
        xAxis.setTextColor(requireContext().getColor(R.color.ink_secondary));
        // Los nombres de los días los pone mostrarGrafico() (resalta "Hoy")
    }

    private void mostrarGrafico(float[] gastosPorDia) {
        gastosPorDiaSemana = gastosPorDia;
        ArrayList<BarEntry> entries = new ArrayList<>();
        for (int i = 0; i < 7; i++) entries.add(new BarEntry(i, gastosPorDia[i]));

        // Hoy en rojo fuerte, los demás días en rojo suave
        int hoy = Fechas.diaSemana(System.currentTimeMillis());
        List<Integer> colores = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            colores.add(requireContext().getColor(i == hoy ? R.color.expense : R.color.expense_soft));
        }

        BarDataSet dataSet = new BarDataSet(entries, "Gastos diarios");
        dataSet.setColors(colores);
        dataSet.setValueTextSize(11f * Navegacion.escalaTexto(requireContext()));
        dataSet.setValueTextColor(requireContext().getColor(R.color.ink_secondary));
        dataSet.setValueFormatter(new ValueFormatter() {
            @Override
            public String getBarLabel(BarEntry barEntry) {
                // Los días sin gastos no llevan etiqueta
                return barEntry.getY() <= 0 ? "" : Moneda.compacto((long) barEntry.getY());
            }
        });

        BarData data = new BarData(dataSet);
        data.setBarWidth(0.6f);
        data.setDrawValues(balanceVisible);

        BarChart chart = vista.findViewById(R.id.weeklyBarChart);
        chart.setData(data);
        // Resalta el nombre de hoy en el eje
        chart.getXAxis().setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                String[] dias = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"};
                int index = (int) value;
                if (index < 0 || index >= dias.length) return "";
                return index == hoy ? "Hoy" : dias[index];
            }
        });
        chart.setContentDescription(describirSemana(gastosPorDia, hoy));
        chart.invalidate();
    }

    /** Lo que dice el lector de pantalla sobre el gráfico: el gasto de cada día hasta hoy. */
    private String describirSemana(float[] gastosPorDia, int hoy) {
        if (!balanceVisible) return "Gráfico de gastos de la semana (montos ocultos)";
        String[] dias = {"lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"};
        StringBuilder texto = new StringBuilder("Gráfico de gastos de la semana. ");
        for (int i = 0; i <= hoy; i++) {
            texto.append(i == hoy ? "Hoy" : Fechas.mayuscula(dias[i])).append(": ")
                    .append(gastosPorDia[i] <= 0 ? "sin gastos" : Moneda.formatear((long) gastosPorDia[i]))
                    .append(". ");
        }
        return texto.toString();
    }
}
