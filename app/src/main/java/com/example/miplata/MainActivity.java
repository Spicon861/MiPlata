package com.example.miplata;

import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** Pantalla de inicio de sesión (Firebase Authentication con correo y contraseña). */
public class MainActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private LinearLayout btnLogin;
    private TextView tvBtnLogin;
    private ImageButton btnTogglePassword;
    private CheckBox cbRemember;
    private boolean passwordVisible = false;

    /** Lo que dura la animación de las barras al abrir la app (themes.xml). */
    private static final long DURACION_SPLASH_MS = 800;
    private final long creada = SystemClock.uptimeMillis();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Al terminar, la pantalla de inicio (logo animado) se desvanece en vez de cortarse
        getSplashScreen().setOnExitAnimationListener(splash -> splash.animate()
                .alpha(0f).setDuration(250).withEndAction(splash::remove).start());

        // Si ya hay sesión abierta y el usuario pidió que se le recordara, entra directo
        // (después de que el logo termine de animarse)
        if (Sesion.usuario() != null) {
            if (Sesion.getRecordar(this)) {
                esperarAnimacionDeInicio(this::irAInicio);
                return;
            }
            Sesion.auth().signOut();
        }

        setContentView(R.layout.activity_main);
        esperarAnimacionDeInicio(null);

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvBtnLogin = findViewById(R.id.tvBtnLogin);
        btnTogglePassword = findViewById(R.id.btnTogglePassword);
        cbRemember = findViewById(R.id.cbRemember);

        btnLogin.setOnClickListener(v -> iniciarSesion());
        Navegacion.alPulsarListo(etPassword, this::iniciarSesion);

        findViewById(R.id.tvForgotPassword).setOnClickListener(v ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));

        findViewById(R.id.tvRegister).setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));

        btnTogglePassword.setOnClickListener(v -> {
            passwordVisible = !passwordVisible;
            if (passwordVisible) {
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                btnTogglePassword.setImageResource(R.drawable.ic_visibility_off);
                btnTogglePassword.setContentDescription("Ocultar contraseña");
            } else {
                etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                btnTogglePassword.setImageResource(R.drawable.ic_visibility);
                btnTogglePassword.setContentDescription("Mostrar contraseña");
            }
            etPassword.setSelection(etPassword.getText().length());
        });
    }

    private void iniciarSesion() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Ingresa un correo válido");
            etEmail.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Ingresa tu contraseña");
            etPassword.requestFocus();
            return;
        }

        setCargando(true);
        Sesion.auth().signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, tarea -> {
                    if (tarea.isSuccessful()) {
                        Sesion.setRecordar(this, cbRemember.isChecked());
                        irAInicio();
                    } else {
                        setCargando(false);
                        Toast.makeText(this, Sesion.mensajeError(tarea.getException()),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void setCargando(boolean cargando) {
        // Deshabilitado se ve gris (bg_button_primary) y el círculo indica que está esperando
        btnLogin.setEnabled(!cargando);
        findViewById(R.id.pbCargando).setVisibility(cargando ? View.VISIBLE : View.GONE);
        tvBtnLogin.setText(cargando ? "Ingresando…" : "Iniciar sesión");
    }

    /**
     * Mantiene la pantalla de inicio hasta que las barras del logo terminan de
     * crecer, para que la animación se vea completa aunque el teléfono sea rápido.
     * despues (opcional) se ejecuta en ese momento, en vez de mostrar esta pantalla.
     */
    private void esperarAnimacionDeInicio(Runnable despues) {
        View raiz = getWindow().getDecorView();
        raiz.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            private boolean listo;

            @Override
            public boolean onPreDraw() {
                if (listo) return despues == null;
                if (SystemClock.uptimeMillis() - creada < DURACION_SPLASH_MS) return false;
                listo = true;
                if (despues == null) {
                    raiz.getViewTreeObserver().removeOnPreDrawListener(this);
                    return true;
                }
                // Va directo a Inicio sin dibujar esta pantalla (no se ve el login)
                despues.run();
                return false;
            }
        });
    }

    private void irAInicio() {
        // Pasa los extras (ej. abrir Pagos desde una notificación)
        Intent intent = new Intent(this, PrincipalActivity.class);
        if (getIntent().getExtras() != null) intent.putExtras(getIntent().getExtras());
        startActivity(intent);
        finish(); // el login no queda detrás: "atrás" desde Inicio sale de la app
    }
}
