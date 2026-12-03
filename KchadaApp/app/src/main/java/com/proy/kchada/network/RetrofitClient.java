package com.proy.kchada.network;

import android.content.Context;
import android.os.Build;

import com.proy.kchada.security.SessionManager;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import com.proy.kchada.offline.OfflineSnapshotInterceptor;
import com.proy.kchada.offline.OfflineMutationInterceptor;
import com.proy.kchada.network.ApiConfig;
import okhttp3.Request;

import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {

    private static Retrofit retrofit;

    public static synchronized Retrofit getClient(
            Context context) {

        if (retrofit == null) {

            Context appContext =
                    context.getApplicationContext();

            SessionManager session =
                    new SessionManager(appContext);

            OkHttpClient client =
                    new OkHttpClient.Builder()
                            .connectTimeout(
                                    15,
                                    TimeUnit.SECONDS
                            )
                            .readTimeout(
                                    30,
                                    TimeUnit.SECONDS
                            )
                            .addInterceptor(chain -> {

                                Request original =
                                        chain.request();

                                Request.Builder builder =
                                        original.newBuilder();

                                String token =
                                        session.getToken();

                                if (token != null) {

                                    builder.header(
                                            "Authorization",
                                            "Bearer " + token
                                    );
                                }

                                return chain.proceed(
                                        builder.build()
                                );
                            })
                            .addInterceptor(new OfflineMutationInterceptor(appContext))
                            .addInterceptor(new OfflineSnapshotInterceptor(appContext))
                            .build();

            String baseUrl = ApiConfig.BASE_URL;

            retrofit = new Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .client(client)
                    .addConverterFactory(
                            GsonConverterFactory.create()
                    )
                    .build();
        }

        return retrofit;
    }

    private static boolean isEmulator() {

        return Build.FINGERPRINT.contains("generic")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("sdk_gphone")
                || Build.PRODUCT.contains("sdk");
    }

    public static ApiService api(Context context) {

        return getClient(context)
                .create(ApiService.class);
    }
}