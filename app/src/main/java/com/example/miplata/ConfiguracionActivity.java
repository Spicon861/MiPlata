package com.example.miplata;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseUser;

/**
 * Configuración (engranaje en Inicio): perfil, cambiar nombre y contraseña,
 * apariencia (modo oscuro), moneda, datos de ejemplo y cerrar sesión.
 */
public class ConfiguracionActivity extends AppCompatActivity {

    private TextView valorTema, valorMoneda, tituloDemo, valorDemo;
    private Datos.Suscripcion suscripcion;
    private boolean enDemo = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Sesion.requerir(this)) return;
        setContentView(R.layout.activity_configuracion);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        mostrarPerfil();

        LinearLayout cuenta = findViewById(R.id.seccionCuenta);
        agregarOpcion(cuenta, R.drawable.ic_person, "Cambiar nombre", "Cómo te saluda la app",
                v -> cambiarNombre());
        agregarOpcion(cuenta, R.drawable.ic_lock, "Cambiar contraseña", null,
                v -> cambiarContrasena());

        LinearLayout preferencias = findViewById(R.id.seccionPreferencias);
        valorTema = agregarOpcion(preferencias, R.drawable.ic_dark_mode, "Apariencia", "",
                v -> elegirTema());
        valorMoneda = agregarOpcion(preferencias, R.drawable.ic_payments, "Moneda", "",
                v -> elegirMoneda());
        mostrarPreferencias();

        View demo = crearOpcion(findViewById(R.id.seccionDemo), R.drawable.ic_visibility, "", "",
                v -> alternarDemo());
        tituloDemo = demo.findViewById(R.id.tvTitulo);
        valorDemo = demo.findViewById(R.id.tvValor);

        View salir = crearOpcion(findViewById(R.id.seccionSesion), R.drawable.ic_logout,
                "Cerrar sesión", null, v -> cerrarSesion());
        ((TextView) salir.findViewById(R.id.tvTitulo)).setTextColor(getColor(R.color.expense));
        ((ImageView) salir.findViewById(R.id.ivIcono)).setColorFilter(getColor(R.color.expense));
        salir.findViewById(R.id.ivIcono).setBackgroundTintList(getColorStateList(R.color.expense_container));
        salir.findViewById(R.id.ivFlecha).setVisibility(View.GONE);

        ((TextView) findViewById(R.id.tvVersion)).setText("MiPlata " + versionApp());
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (Sesion.usuario() == null) return;
        suscripcion = Datos.escuchar(estado -> {
            enDemo = estado.demo;
            tituloDemo.setText(enDemo ? "Salir de la demo" : "Ver la demo de nuevo");
            valorDemo.setText(enDemo
                    ? "Ahora ves datos de ejemplo"
                    : "Datos de ejemplo para conocer la app");
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (suscripcion != null) suscripcion.cancelar();
    }

    // ===== Filas =====

    /** Agrega una opción y devuelve el TextView del valor, para actualizarlo después. */
    private TextView agregarOpcion(LinearLayout seccion, @DrawableRes int icono, String titulo,
                                   String valor, View.OnClickListener alTocar) {
        return crearOpcion(seccion, icono, titulo, valor, alTocar).findViewById(R.id.tvValor);
    }

    private View crearOpcion(LinearLayout seccion, @DrawableRes int icono, String titulo,
                             String valor, View.OnClickListener alTocar) {
        View fila = LayoutInflater.from(this).inflate(R.layout.item_ajuste, seccion, false);
        ((ImageView) fila.findViewById(R.id.ivIcono)).setImageResource(icono);
        ((TextView) fila.findViewById(R.id.tvTitulo)).setText(titulo);
        TextView tvValor = fila.findViewById(R.id.tvValor);
        if (valor == null) tvValor.setVisibility(View.GONE);
        else tvValor.setText(valor);
        fila.setOnClickListener(alTocar);
        seccion.addView(fila);
        return fila;
    }

    private void mostrarPerfil() {
        FirebaseUser u = Sesion.usuario();
        String nombre = u == null || u.getDisplayName() == null ? "" : u.getDisplayName().trim();
        String correo = u == null || u.getEmail() == null ? "" : u.getEmail();
        ((TextView) findViewById(R.id.tvNombre)).setText(nombre.isEmpty() ? "Sin nombre" : nombre);
        ((TextView) findViewById(R.id.tvCorreo)).setText(correo);
        String base = nombre.isEmpty() ? correo : nombre;
        ((TextView) findViewById(R.id.tvInicial)).setText(
                base.isEmpty() ? "?" : base.substring(0, 1).toUpperCase(Fechas.CO));
    }

    private void mostrarPreferencias() {
        valorTema.setText(Ajustes.NOMBRES_TEMA[Ajustes.getTema(this)]);
        valorMoneda.setText(Moneda.actual().etiqueta() + " · " + Moneda.formatear(1_234_567));
    }

    // ===== Cuenta =====

    private void cambiarNombre() {
        View campos = LayoutInflater.from(this).inflate(R.layout.dialog_nombre, null, false);
        TextInputLayout til = campos.findViewById(R.id.tilNombre);
        TextInputEditText et = campos.findViewById(R.id.etNombre);
        FirebaseUser u = Sesion.usuario();
        if (u != null && u.getDisplayName() != null) {
            et.setText(u.getDisplayName());
            et.setSelection(et.length());
        }

        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle("Cambiar nombre")
                .setView(campos)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", null) // se maneja abajo para no cerrar si hay error
                .show();
        Navegacion.alPulsarListo(et, () -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick());
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            String nombre = et.getText() == null ? "" : et.getText().toString().trim();
            if (nombre.isEmpty()) {
                til.setError("Escribe tu nombre");
                return;
            }
            b.setEnabled(false);
            campos.findViewById(R.id.pbDialogo).setVisibility(View.VISIBLE);
            Sesion.cambiarNombre(nombre).addOnCompleteListener(this, tarea -> {
                if (tarea.isSuccessful()) {
                    dialogo.dismiss();
                    mostrarPerfil();
                    Toast.makeText(this, "Nombre actualizado", Toast.LENGTH_SHORT).show();
                } else {
                    b.setEnabled(true);
                    campos.findViewById(R.id.pbDialogo).setVisibility(View.GONE);
                    til.setError(Sesion.mensajeError(tarea.getException()));
                }
            });
        });
    }

    private void cambiarContrasena() {
        View campos = LayoutInflater.from(this).inflate(R.layout.dialog_contrasena, null, false);
        TextInputLayout tilActual = campos.findViewById(R.id.tilActual);
        TextInputLayout tilNueva = campos.findViewById(R.id.tilNueva);
        TextInputLayout tilConfirmar = campos.findViewById(R.id.tilConfirmar);

        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle("Cambiar contraseña")
                .setView(campos)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Cambiar", null)
                .show();
        Navegacion.alPulsarListo(tilConfirmar.getEditText(),
                () -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE).performClick());
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            String actual = texto(tilActual);
            String nueva = texto(tilNueva);
            String confirmar = texto(tilConfirmar);
            tilActual.setError(null);
            tilNueva.setError(null);
            tilConfirmar.setError(null);

            if (actual.isEmpty()) {
                tilActual.setError("Escribe tu contraseña actual");
                return;
            }
            if (nueva.length() < 6) {
                tilNueva.setError("Mínimo 6 caracteres");
                return;
            }
            if (!nueva.equals(confirmar)) {
                tilConfirmar.setError("Las contraseñas no coinciden");
                return;
            }
            if (nueva.equals(actual)) {
                tilNueva.setError("Debe ser diferente a la actual");
                return;
            }

            b.setEnabled(false);
            campos.findViewById(R.id.pbDialogo).setVisibility(View.VISIBLE);
            Sesion.cambiarContrasena(actual, nueva).addOnCompleteListener(this, tarea -> {
                if (tarea.isSuccessful()) {
                    dialogo.dismiss();
                    Toast.makeText(this, "Contraseña actualizada", Toast.LENGTH_SHORT).show();
                    return;
                }
                b.setEnabled(true);
                campos.findViewById(R.id.pbDialogo).setVisibility(View.GONE);
                String error = Sesion.mensajeError(tarea.getException());
                if (tarea.getException() instanceof Sesion.ContrasenaActualIncorrecta) tilActual.setError(error);
                else tilNueva.setError(error);
            });
        });
    }

    private static String texto(TextInputLayout til) {
        return til.getEditText() == null || til.getEditText().getText() == null
                ? "" : til.getEditText().getText().toString();
    }

    // ===== Preferencias =====

    private void elegirTema() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Apariencia")
                .setSingleChoiceItems(Ajustes.NOMBRES_TEMA, Ajustes.getTema(this), (d, elegido) -> {
                    d.dismiss();
                    // Android vuelve a dibujar las pantallas con los colores del tema elegido
                    Ajustes.setTema(this, elegido);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void elegirMoneda() {
        String[] opciones = new String[Moneda.DIVISAS.length];
        int actual = 0;
        for (int i = 0; i < opciones.length; i++) {
            opciones[i] = Moneda.DIVISAS[i].etiqueta();
            if (Moneda.DIVISAS[i] == Moneda.actual()) actual = i;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Moneda")
                .setSingleChoiceItems(opciones, actual, (d, elegido) -> {
                    d.dismiss();
                    Ajustes.setMoneda(this, Moneda.DIVISAS[elegido].codigo);
                    mostrarPreferencias();
                    Toast.makeText(this,
                            "Cambia el símbolo y el formato. Tus montos no se convierten.",
                            Toast.LENGTH_LONG).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ===== Demo y sesión =====

    private void alternarDemo() {
        if (enDemo) {
            Demo.preguntarSalir(this, this::finish);
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("¿Ver la demo de nuevo?")
                .setMessage("La app mostrará datos de ejemplo. Tus movimientos no se borran: "
                        + "vuelven a aparecer cuando salgas de la demo.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Ver demo", (d, w) -> {
                    Datos.setDemo(true);
                    finish();
                })
                .show();
    }

    private void cerrarSesion() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("¿Cerrar sesión?")
                .setMessage("Tendrás que ingresar tu correo y contraseña de nuevo.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Cerrar sesión", (d, w) -> Sesion.cerrar(this))
                .show();
    }

    private String versionApp() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }
}
