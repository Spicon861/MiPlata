package com.example.miplata;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Si ya hay sesión abierta y el usuario pidió que se le recordara, entra directo
        if (Sesion.usuario() != null) {
            if (Sesion.getRecordar(this)) {
                irAInicio();
                return;
            }
            Sesion.auth().signOut();
        }

        setContentView(R.layout.activity_main);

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

    private void irAInicio() {
        // Pasa los extras (ej. abrir Pagos desde una notificación)
        Intent intent = new Intent(this, PrincipalActivity.class);
        if (getIntent().getExtras() != null) intent.putExtras(getIntent().getExtras());
        startActivity(intent);
        finish(); // el login no queda detrás: "atrás" desde Inicio sale de la app
    }
}
