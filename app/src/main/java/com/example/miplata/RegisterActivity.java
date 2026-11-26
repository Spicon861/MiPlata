package com.example.miplata;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends AppCompatActivity {

    private EditText etName, etRegisterEmail, etRegisterPassword, etConfirmPassword;
    private LinearLayout btnCreateAccount;
    private TextView tvBtnCrear;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        etName = findViewById(R.id.etName);
        etRegisterEmail = findViewById(R.id.etRegisterEmail);
        etRegisterPassword = findViewById(R.id.etRegisterPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnCreateAccount = findViewById(R.id.btnCreateAccount);
        tvBtnCrear = findViewById(R.id.tvBtnCrear);

        btnCreateAccount.setOnClickListener(v -> crearCuenta());
        Navegacion.alPulsarListo(etConfirmPassword, this::crearCuenta);
        findViewById(R.id.tvGoToLogin).setOnClickListener(v -> finish());
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
    }

    private void crearCuenta() {
        String name = etName.getText().toString().trim();
        String email = etRegisterEmail.getText().toString().trim();
        String password = etRegisterPassword.getText().toString();
        String confirmPassword = etConfirmPassword.getText().toString();

        if (TextUtils.isEmpty(name)) {
            etName.setError("Ingresa tu nombre");
            etName.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etRegisterEmail.setError("Ingresa un correo válido");
            etRegisterEmail.requestFocus();
            return;
        }
        if (password.length() < 6) {
            etRegisterPassword.setError("Mínimo 6 caracteres");
            etRegisterPassword.requestFocus();
            return;
        }
        if (!password.equals(confirmPassword)) {
            etConfirmPassword.setError("Las contraseñas no coinciden");
            etConfirmPassword.requestFocus();
            return;
        }

        setCargando(true);
        Sesion.auth().createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, tarea -> {
                    if (!tarea.isSuccessful() || tarea.getResult().getUser() == null) {
                        setCargando(false);
                        Toast.makeText(this, Sesion.mensajeError(tarea.getException()),
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    FirebaseUser usuario = tarea.getResult().getUser();
                    guardarPerfil(usuario, name, email);

                    // El nombre queda en la cuenta para el saludo "¡Hola, …!"
                    usuario.updateProfile(new UserProfileChangeRequest.Builder()
                                    .setDisplayName(name).build())
                            .addOnCompleteListener(this, t -> irAInicio());
                });
    }

    /** Crea usuarios/{uid}/perfil en la base de datos. */
    private void guardarPerfil(FirebaseUser usuario, String nombre, String correo) {
        Map<String, Object> perfil = new HashMap<>();
        perfil.put("nombre", nombre);
        perfil.put("correo", correo);
        perfil.put("creado", System.currentTimeMillis());
        perfil.put("demo", true); // las cuentas nuevas empiezan viendo datos de ejemplo
        FirebaseDatabase.getInstance().getReference("usuarios")
                .child(usuario.getUid()).child("perfil").setValue(perfil);
    }

    private void setCargando(boolean cargando) {
        // Deshabilitado se ve gris (bg_button_primary) y el círculo indica que está esperando
        btnCreateAccount.setEnabled(!cargando);
        findViewById(R.id.pbCargando).setVisibility(cargando ? View.VISIBLE : View.GONE);
        tvBtnCrear.setText(cargando ? "Creando cuenta…" : "Crear cuenta");
    }

    private void irAInicio() {
        Sesion.setRecordar(this, true);
        Intent intent = new Intent(this, PrincipalActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
