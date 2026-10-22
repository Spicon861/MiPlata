package com.example.miplata;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Hoja inferior con el detalle de un pago programado (sheet_pago.xml):
 * sus datos y los botones Marcar como pagado, Editar y Eliminar.
 */
final class DetallePago {

    private DetallePago() {}

    static void mostrar(Context context, Pago p, boolean enDemo) {
        BottomSheetDialog hoja = new BottomSheetDialog(context);
        View v = LayoutInflater.from(context).inflate(R.layout.sheet_pago, null, false);

        ((ImageView) v.findViewById(R.id.ivIcono)).setImageResource(Categorias.buscar(p.categoria).icono);
        ((TextView) v.findViewById(R.id.tvTitulo)).setText(p.nombre);
        ((TextView) v.findViewById(R.id.tvCuando)).setText(p.cuando());
        ((TextView) v.findViewById(R.id.tvMonto)).setText(Moneda.formatear(p.monto));

        Pago.Estado estado = p.estado();
        TextView tvEstado = v.findViewById(R.id.tvEstado);
        tvEstado.setText(estado.etiqueta);
        tvEstado.setTextColor(context.getColor(estado.color));
        tvEstado.setBackgroundTintList(context.getColorStateList(estado.fondo));

        LinearLayout datos = v.findViewById(R.id.contenedorDatos);
        agregarDato(datos, p.pagado ? "Vencía" : "Vence", Fechas.diaCompleto(p.vence));
        agregarDato(datos, "Se repite", p.nombreFrecuencia());
        agregarDato(datos, "Categoría", p.categoria);
        agregarDato(datos, "Cuenta", p.cuenta.isEmpty() ? "Sin cuenta" : p.cuenta);
        if (p.ultimoPago != null) agregarDato(datos, "Último pago", Fechas.diaCompleto(p.ultimoPago));

        boolean editable = !enDemo && p.id != null;
        v.findViewById(R.id.btnMarcarPagado).setVisibility(editable && !p.pagado ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.accionesPago).setVisibility(editable ? View.VISIBLE : View.GONE);
        v.findViewById(R.id.tvAvisoDemo).setVisibility(editable ? View.GONE : View.VISIBLE);

        v.findViewById(R.id.btnMarcarPagado).setOnClickListener(b -> {
            hoja.dismiss();
            PagosFragment.confirmarPago(context, p, enDemo);
        });
        v.findViewById(R.id.btnEditar).setOnClickListener(b -> {
            hoja.dismiss();
            context.startActivity(NuevoPagoActivity.paraEditar(context, p));
        });
        v.findViewById(R.id.btnEliminar).setOnClickListener(b ->
                new MaterialAlertDialogBuilder(context)
                        .setTitle("¿Eliminar " + p.nombre + "?")
                        .setMessage("Dejarás de ver este pago y sus recordatorios. "
                                + "Los gastos que ya registraste con él no se borran.")
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Eliminar", (d, w) -> {
                            Datos.eliminarPago(p.id);
                            hoja.dismiss();
                            Toast.makeText(context, "Pago eliminado", Toast.LENGTH_SHORT).show();
                        })
                        .show());

        hoja.setContentView(v);
        hoja.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        hoja.getBehavior().setSkipCollapsed(true);
        hoja.show();
    }

    private static void agregarDato(LinearLayout contenedor, String etiqueta, String valor) {
        View fila = LayoutInflater.from(contenedor.getContext()).inflate(R.layout.item_dato, contenedor, false);
        ((TextView) fila.findViewById(R.id.tvEtiqueta)).setText(etiqueta);
        ((TextView) fila.findViewById(R.id.tvValor)).setText(valor);
        contenedor.addView(fila);
    }
}
