package com.example.miplata;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Sección Historial: movimientos del mes agrupados por día, con filtros y buscador. */
public class HistorialFragment extends Fragment {

    private static final int FILTRO_TODOS = 0;
    private static final int FILTRO_GASTOS = 1;
    private static final int FILTRO_INGRESOS = 2;

    private View vista;
    private LinearLayout ledgerContainer;
    private TextView tvSinResultados;

    private Datos.Suscripcion suscripcion;
    /** Animación de las barras hasta que llegan los datos la primera vez. */
    private Cargando cargando;
    private List<Movimiento> movimientos = new ArrayList<>();
    /** Con fecha futura: se listan pero no suman en el resumen del mes. */
    private List<Movimiento> programados = new ArrayList<>();
    private int filtro = FILTRO_TODOS;
    private String busqueda = "";
    /** 0 = este mes, -1 = el anterior, … */
    private int mes = 0;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_historial, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        cargando = new Cargando(view);
        cargando.mostrar();
        vista = view;
        ledgerContainer = view.findViewById(R.id.ledgerContainer);
        tvSinResultados = view.findViewById(R.id.tvSinResultados);

        view.findViewById(R.id.btnMesAnterior).setOnClickListener(v -> cambiarMes(-1));
        view.findViewById(R.id.btnMesSiguiente).setOnClickListener(v -> cambiarMes(1));

        View.OnClickListener noDisponible = v -> Toast.makeText(requireContext(),
                "Disponible en una próxima versión", Toast.LENGTH_SHORT).show();
        view.findViewById(R.id.btnFiltros).setOnClickListener(noDisponible);
        view.findViewById(R.id.btnExportar).setOnClickListener(noDisponible);

        Navegacion.crearChips(view.findViewById(R.id.filterChipsContainer),
                new String[]{"Todos", "Gastos", "Ingresos"},
                posicion -> {
                    filtro = posicion;
                    mostrarMovimientos();
                });

        EditText etBuscar = view.findViewById(R.id.etBuscar);
        etBuscar.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                busqueda = normalizar(s.toString().trim());
                mostrarMovimientos();
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        suscripcion = Datos.escuchar(estado -> {
            cargando.ocultar();
            Demo.configurarAviso(vista, estado.demo);
            movimientos = estado.movimientos;
            programados = estado.programados;
            mostrarMovimientos();
        });
    }

    @Override
    public void onStop() {
        super.onStop();
        if (suscripcion != null) suscripcion.cancelar();
    }

    private void cambiarMes(int delta) {
        if (mes + delta > ultimoMesConDatos()) return;
        mes += delta;
        mostrarMovimientos();
    }

    /** Hasta dónde se puede avanzar: este mes, o el del último movimiento programado. */
    private int ultimoMesConDatos() {
        if (programados.isEmpty()) return 0;
        long ultimo = programados.get(programados.size() - 1).fecha;
        int meses = 0;
        while (Fechas.inicioMes(meses + 1) <= ultimo) meses++;
        return meses;
    }

    private boolean pasaFiltro(Movimiento m) {
        if (filtro == FILTRO_GASTOS && !m.esGasto()) return false;
        if (filtro == FILTRO_INGRESOS && m.esGasto()) return false;
        return busqueda.isEmpty()
                || normalizar(m.titulo()).contains(busqueda)
                || normalizar(m.categoria).contains(busqueda);
    }

    /** Minúsculas y sin tildes, para que "nomina" encuentre "Nómina". */
    private static String normalizar(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    private void mostrarMovimientos() {
        long desde = Fechas.inicioMes(mes);
        long hasta = Fechas.inicioMes(mes + 1);

        ((TextView) vista.findViewById(R.id.tvMes)).setText(Fechas.mesAnio(desde));
        vista.findViewById(R.id.btnMesSiguiente).setAlpha(mes < ultimoMesConDatos() ? 1f : 0.3f);

        // Del más reciente al más antiguo: primero los programados (más lejano primero)
        // y luego los que ya ocurrieron
        List<Movimiento> todos = new ArrayList<>();
        for (int i = programados.size() - 1; i >= 0; i--) todos.add(programados.get(i));
        todos.addAll(movimientos);

        // Resumen del mes (sin filtros y sin programados: lo que realmente entró y salió)
        long ingresos = 0, gastos = 0;
        List<Movimiento> delMes = new ArrayList<>();
        for (Movimiento m : todos) {
            if (m.fecha < desde || m.fecha >= hasta) continue;
            delMes.add(m);
            if (m.esProgramado()) continue;
            if (m.esGasto()) gastos += m.monto;
            else ingresos += m.monto;
        }
        ((TextView) vista.findViewById(R.id.tvIngresosMes)).setText(Moneda.conSigno(ingresos));
        ((TextView) vista.findViewById(R.id.tvGastosMes)).setText(Moneda.conSigno(gastos));

        // Lista agrupada por día (los movimientos ya vienen del más reciente al más antiguo)
        ledgerContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        LinearLayout filas = null;
        long diaActual = -1;
        for (Movimiento m : delMes) {
            if (!pasaFiltro(m)) continue;
            long dia = Fechas.inicioDia(m.fecha);
            if (dia != diaActual) {
                View grupo = inflater.inflate(R.layout.item_grupo, ledgerContainer, false);
                ((TextView) grupo.findViewById(R.id.tvTituloGrupo)).setText(Fechas.tituloDia(m.fecha));
                filas = grupo.findViewById(R.id.contenedorFilas);
                ledgerContainer.addView(grupo);
                diaActual = dia;
            }
            filas.addView(m.crearFila(inflater, filas));
        }

        boolean vacio = ledgerContainer.getChildCount() == 0;
        tvSinResultados.setVisibility(vacio ? View.VISIBLE : View.GONE);
        if (vacio) {
            boolean sinDatos = todos.isEmpty();
            tvSinResultados.setText(sinDatos
                    ? "Aún no tienes movimientos. Toca + abajo para registrar el primero."
                    : delMes.isEmpty() ? "No hay movimientos en este mes"
                    : "No hay movimientos que coincidan");
        }
    }
}
