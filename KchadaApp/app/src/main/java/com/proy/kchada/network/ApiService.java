package com.proy.kchada.network;

import com.google.gson.JsonObject;
import com.proy.kchada.models.AuthResponse;
import com.proy.kchada.models.LoginRequest;
import com.proy.kchada.models.RegisterRequest;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;

public interface ApiService {

    @POST("api/auth/login")
    Call<AuthResponse> login(
            @Body LoginRequest request
    );

    @POST("api/auth/register")
    Call<AuthResponse> register(
            @Body RegisterRequest request
    );

    @GET("api/auth/me")
    Call<JsonObject> me();

    @POST("api/auth/logout")
    Call<Void> logout();
}