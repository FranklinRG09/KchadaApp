package com.proy.kchada.marketplace;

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

public final class MarketplaceClient {
    private static volatile MarketApi api;

    private MarketplaceClient() {}

    public static MarketApi api(Context context) {
        if (api == null) {
            synchronized (MarketplaceClient.class) {
                if (api == null) {
                    Context appContext = context.getApplicationContext();
                    SessionManager session = new SessionManager(appContext);
                    String baseUrl = ApiConfig.BASE_URL;
                    OkHttpClient client = new OkHttpClient.Builder()
                            .connectTimeout(12, TimeUnit.SECONDS)
                            .readTimeout(20, TimeUnit.SECONDS)
                            .addInterceptor(chain -> {
                                okhttp3.Request original = chain.request();
                                okhttp3.Request.Builder request = original.newBuilder();
                                String token = session.getToken();
                                if (token != null && !token.isEmpty()) {
                                    request.header("Authorization", "Bearer " + token);
                                }
                                return chain.proceed(request.build());
                            })
                            .addInterceptor(new OfflineMutationInterceptor(appContext))
                            .addInterceptor(new OfflineSnapshotInterceptor(appContext))
                            .build();
                    api = new Retrofit.Builder()
                            .baseUrl(baseUrl)
                            .client(client)
                            .addConverterFactory(GsonConverterFactory.create())
                            .build()
                            .create(MarketApi.class);
                }
            }
        }
        return api;
    }

    private static boolean isEmulator() {
        return Build.FINGERPRINT.contains("generic")
                || Build.FINGERPRINT.contains("emulator")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("sdk_gphone")
                || Build.MANUFACTURER.contains("Genymotion");
    }
}
