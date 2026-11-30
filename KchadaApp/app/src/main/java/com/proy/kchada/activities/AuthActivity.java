package com.proy.kchada.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.proy.kchada.R;
import com.proy.kchada.models.AuthResponse;
import com.proy.kchada.models.LoginRequest;
import com.proy.kchada.models.RegisterRequest;
import com.proy.kchada.network.RetrofitClient;
import com.proy.kchada.security.SessionManager;

import java.io.IOException;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AuthActivity extends AppCompatActivity {

    private TextView tabLogin;
    private TextView tabRegister;
    private TextView btnLogin;
    private TextView btnRegister;
    private TextView tvAuthError;

    private EditText etLoginEmail;
    private EditText etLoginPassword;

    private EditText etName;
    private EditText etLastName;
    private EditText etRegisterEmail;
    private EditText etRegisterPassword;
    private EditText etConfirmPassword;

    private View loginForm;
    private View registerForm;

    private ProgressBar authProgress;

    private SessionManager sessionManager;

    private boolean loading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_auth);

        sessionManager = new SessionManager(this);

        bindViews();
        configureActions();

        showRegister(false);
    }

    private void bindViews() {

        tabLogin = findViewById(R.id.tabLogin);
        tabRegister = findViewById(R.id.tabRegister);

        loginForm = findViewById(R.id.loginForm);
        registerForm = findViewById(R.id.registerForm);

        btnLogin = findViewById(R.id.btnLogin);
        btnRegister = findViewById(R.id.btnRegister);

        etLoginEmail = findViewById(R.id.etLoginEmail);
        etLoginPassword = findViewById(R.id.etLoginPassword);

        etName = findViewById(R.id.etName);
        etLastName = findViewById(R.id.etLastName);
        etRegisterEmail = findViewById(R.id.etRegisterEmail);
        etRegisterPassword = findViewById(R.id.etRegisterPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);

        tvAuthError = findViewById(R.id.tvAuthError);
        authProgress = findViewById(R.id.authProgress);
    }

    private void configureActions() {

        tabLogin.setOnClickListener(
                view -> showRegister(false)
        );

        tabRegister.setOnClickListener(
                view -> showRegister(true)
        );

        btnLogin.setOnClickListener(
                view -> login()
        );

        btnRegister.setOnClickListener(
                view -> register()
        );

        findViewById(R.id.btnForgot).setOnClickListener(
                view -> showPendingFeature(
                        "Recuperación de contraseña",
                        "La recuperación por correo estará disponible más adelante."
                )
        );

        findViewById(R.id.btnGoogle).setOnClickListener(
                view -> showPendingFeature(
                        "Ingresar con Google",
                        "Esta opción no está disponible por el momento. Próximamente podrás ingresar con tu cuenta de Google."
                )
        );
    }

    private void showRegister(boolean register) {

        if (loading) {
            return;
        }

        loginForm.setVisibility(
                register ? View.GONE : View.VISIBLE
        );

        registerForm.setVisibility(
                register ? View.VISIBLE : View.GONE
        );

        tabLogin.setBackgroundResource(
                register
                        ? android.R.color.transparent
                        : R.drawable.bg_blue_pill
        );

        tabRegister.setBackgroundResource(
                register
                        ? R.drawable.bg_blue_pill
                        : android.R.color.transparent
        );

        tabLogin.setTextColor(
                ContextCompat.getColor(
                        this,
                        register ? R.color.k_text : R.color.k_white
                )
        );

        tabRegister.setTextColor(
                ContextCompat.getColor(
                        this,
                        register ? R.color.k_white : R.color.k_text
                )
        );

        tvAuthError.setVisibility(View.GONE);
    }

    private void login() {

        if (loading) {
            return;
        }

        String email = etLoginEmail.getText()
                .toString()
                .trim();

        String password = etLoginPassword.getText()
                .toString();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Ingresa un correo válido");
            return;
        }

        if (password.isEmpty()) {
            showError("Ingresa tu contraseña");
            return;
        }

        showLoading(true);

        RetrofitClient.api(this)
                .login(new LoginRequest(email, password))
                .enqueue(new Callback<AuthResponse>() {

                    @Override
                    public void onResponse(
                            Call<AuthResponse> call,
                            Response<AuthResponse> response) {

                        showLoading(false);

                        if (response.isSuccessful()
                                && response.body() != null) {

                            saveAndEnter(response.body());

                        } else {

                            showError(
                                    readError(
                                            response.errorBody()
                                    )
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<AuthResponse> call,
                            Throwable throwable) {

                        showLoading(false);

                        showError(
                                "No se pudo conectar. Inténtalo nuevamente."
                        );
                    }
                });
    }

    private void register() {

        if (loading) {
            return;
        }

        String name = etName.getText()
                .toString()
                .trim();

        String lastName = etLastName.getText()
                .toString()
                .trim();

        String email = etRegisterEmail.getText()
                .toString()
                .trim();

        String password = etRegisterPassword.getText()
                .toString();

        String confirm = etConfirmPassword.getText()
                .toString();

        if (name.isEmpty() || lastName.isEmpty()) {
            showError("Ingresa tus nombres y apellidos");
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Ingresa un correo válido");
            return;
        }

        if (password.length() < 8) {
            showError(
                    "La contraseña debe tener al menos 8 caracteres"
            );
            return;
        }

        if (!password.equals(confirm)) {
            showError("Las contraseñas no coinciden");
            return;
        }

        String fullName = name + " " + lastName;

        RegisterRequest request = new RegisterRequest(
                fullName,
                email,
                password,
                confirm
        );

        showLoading(true);

        RetrofitClient.api(this)
                .register(request)
                .enqueue(new Callback<AuthResponse>() {

                    @Override
                    public void onResponse(
                            Call<AuthResponse> call,
                            Response<AuthResponse> response) {

                        showLoading(false);

                        if (response.isSuccessful()
                                && response.body() != null) {

                            saveAndEnter(response.body());

                        } else {

                            showError(
                                    readError(
                                            response.errorBody()
                                    )
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<AuthResponse> call,
                            Throwable throwable) {

                        showLoading(false);

                        showError(
                                "No se pudo conectar. Inténtalo nuevamente."
                        );
                    }
                });
    }

    private void saveAndEnter(AuthResponse response) {

        if (response.getToken() == null
                || response.getToken().isBlank()) {

            showError("No se pudo iniciar sesión");
            return;
        }

        String fullName = response.getUser() != null
                ? response.getUser().getFullName()
                : "";

        try {

            sessionManager.saveSession(
                    response.getToken(),
                    response.getExpiresIn(),
                    fullName
            );

        } catch (IllegalStateException exception) {

            showError("No se pudo guardar la sesión");
            return;
        }

        Intent intent = new Intent(
                this,
                MainActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private String readError(ResponseBody errorBody) {

        if (errorBody == null) {
            return "No se pudo completar la solicitud";
        }

        try {

            JsonObject error = JsonParser.parseString(
                    errorBody.string()
            ).getAsJsonObject();

            if (error.has("message")) {
                return error.get("message").getAsString();
            }

        } catch (Exception ignored) {
        } finally {
            errorBody.close();
        }

        return "No se pudo completar la solicitud";
    }

    private void showLoading(boolean show) {

        loading = show;

        authProgress.setVisibility(
                show ? View.VISIBLE : View.GONE
        );

        btnLogin.setEnabled(!show);
        btnRegister.setEnabled(!show);

        tabLogin.setEnabled(!show);
        tabRegister.setEnabled(!show);

        if (show) {
            tvAuthError.setVisibility(View.GONE);
        }
    }

    private void showError(String message) {

        tvAuthError.setText(message);
        tvAuthError.setVisibility(View.VISIBLE);
    }

    private void showPendingFeature(
            String title,
            String message) {

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Entendido", null)
                .show();
    }
}