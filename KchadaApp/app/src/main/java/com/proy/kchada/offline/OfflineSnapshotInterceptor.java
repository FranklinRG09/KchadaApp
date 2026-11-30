package com.proy.kchada.offline;

import android.content.Context;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class OfflineSnapshotInterceptor implements Interceptor {
    private final OfflineSnapshotStore store;

    public OfflineSnapshotInterceptor(Context context) {
        store = new OfflineSnapshotStore(context);
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        if (!"GET".equalsIgnoreCase(request.method())) return chain.proceed(request);

        String url = request.url().toString();
        try {
            Response response = chain.proceed(request);
            if (response.isSuccessful() && response.body() != null) {
                try {
                    ResponseBody peek = response.peekBody(350001);
                    String json = peek.string();
                    if (json.length() <= 350000 && (json.startsWith("{") || json.startsWith("["))) {
                        store.put(url, json);
                    }
                } catch (Exception ignored) {
                }
            }
            return response;
        } catch (IOException exception) {
            String cached = store.get(url);
            if (cached == null) throw exception;
            return new Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("Copia local sin conexión")
                    .header("X-Kchada-Offline", "true")
                    .body(ResponseBody.create(MediaType.parse("application/json; charset=utf-8"), cached))
                    .build();
        }
    }
}
