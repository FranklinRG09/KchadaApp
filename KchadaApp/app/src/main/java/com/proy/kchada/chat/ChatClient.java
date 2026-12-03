package com.proy.kchada.chat;

import android.content.Context;
import android.os.Build;

import com.proy.kchada.security.SessionManager;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import com.proy.kchada.offline.OfflineSnapshotInterceptor;
import com.proy.kchada.offline.OfflineMutationInterceptor;
import com.proy.kchada.network.ApiConfig;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class ChatClient {

    private static volatile ChatApi api;

    private ChatClient() {
    }

    public static ChatApi api(Context context) {

        if (api == null) {

            synchronized (ChatClient.class) {

                if (api == null) {

                    Context appContext =
                            context.getApplicationContext();

                    SessionManager sessionManager =
                            new SessionManager(appContext);

                    OkHttpClient client =
                            new OkHttpClient.Builder()
                                    .connectTimeout(
                                            15,
                                            TimeUnit.SECONDS
                                    )
                                    .readTimeout(
                                            25,
                                            TimeUnit.SECONDS
                                    )
                                    .writeTimeout(
                                            25,
                                            TimeUnit.SECONDS
                                    )
                                    .addInterceptor(chain -> {

                                        okhttp3.Request original =
                                                chain.request();

                                        okhttp3.Request.Builder builder =
                                                original.newBuilder();

                                        String token =
                                                sessionManager.getToken();

                                        if (token != null
                                                && !token.isEmpty()) {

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

                    Retrofit retrofit =
                            new Retrofit.Builder()
                                    .baseUrl(baseUrl())
                                    .client(client)
                                    .addConverterFactory(
                                            GsonConverterFactory.create()
                                    )
                                    .build();

                    api = retrofit.create(ChatApi.class);
                }
            }
        }

        return api;
    }

    private static String baseUrl() {

        return ApiConfig.BASE_URL;
    }
}
