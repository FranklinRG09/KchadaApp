package com.proy.kchada.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.google.gson.JsonObject;

import com.proy.kchada.R;
import com.proy.kchada.network.RetrofitClient;
import com.proy.kchada.security.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SplashActivity extends AppCompatActivity {

    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_splash);

        sessionManager = new SessionManager(this);

        String token = sessionManager.getToken();

        if (token == null) {
            openAuth();
            return;
        }

        validateSession();
    }

    private void validateSession() {

        RetrofitClient.api(this)
                .me()
                .enqueue(new Callback<JsonObject>() {

                    @Override
                    public void onResponse(
                            Call<JsonObject> call,
                            Response<JsonObject> response) {

                        if (response.isSuccessful()) {
                            openMain();
                        } else {
                            sessionManager.clear();
                            openAuth();
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<JsonObject> call,
                            Throwable throwable) {

                        openAuth();
                    }
                });
    }

    private void openAuth() {
        navigate(AuthActivity.class);
    }

    private void openMain() {
        navigate(MainActivity.class);
    }

    private void navigate(Class<?> destination) {

        Intent intent = new Intent(
                this,
                destination
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}