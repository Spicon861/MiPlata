package com.example.miplata;

import android.os.Bundle;
import android.view.View;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;

public class ForgotPasswordActivity extends AppCompatActivity {

    private EditText etRecoveryEmail;
    private LinearLayout btnSendRecovery;
    private TextView tvBtnEnviar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        etRecoveryEmail = findViewById(R.id.etRecoveryEmail);
        btnSendRecovery = findViewById(R.id.btnSendRecovery);
        tvBtnEnviar = findViewById(R.id.tvBtnEnviar);

        btnSendRecovery.setOnClickListener(v -> enviarEnlace());
        Navegacion.alPulsarListo(etRecoveryEmail, this::enviarEnlace);
        findViewById(R.id.tvBackToLogin).setOnClickListener(v -> finish());
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
    }

    private void enviarEnlace() {
        String email = etRecoveryEmail.getText().toString().trim();

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etRecoveryEmail.setError("Ingresa un correo válido");
            etRecoveryEmail.requestFocus();
            return;
        }

        setCargando(true);
        Sesion.auth().sendPasswordResetEmail(email)
                .addOnCompleteListener(this, tarea -> {
                    Exception e = tarea.getException();
                    // Solo mostramos error si es de conexión o de abuso. Para cualquier otro
                    // caso damos el mismo mensaje, así nadie puede averiguar qué correos
                    // tienen cuenta en MiPlata.
                    if (e instanceof FirebaseNetworkException || e instanceof FirebaseTooManyRequestsException) {
                        setCargando(false);
                        Toast.makeText(this, Sesion.mensajeError(e), Toast.LENGTH_LONG).show();
                        return;
                    }
                    Toast.makeText(this,
                            "Si el correo está registrado, te llegará un enlace para cambiar la contraseña.",
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void setCargando(boolean cargando) {
        // Deshabilitado se ve gris (bg_button_primary) y el círculo indica que está esperando
        btnSendRecovery.setEnabled(!cargando);
        findViewById(R.id.pbCargando).setVisibility(cargando ? View.VISIBLE : View.GONE);
        tvBtnEnviar.setText(cargando ? "Enviando…" : "Enviar enlace");
    }
}
