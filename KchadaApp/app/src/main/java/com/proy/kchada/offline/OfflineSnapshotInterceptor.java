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
    private final Context context;
    private final OfflineSnapshotStore store;

    public OfflineSnapshotInterceptor(Context context) {
        this.context = context.getApplicationContext();
        store = new OfflineSnapshotStore(this.context);
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        if (!"GET".equalsIgnoreCase(request.method())) return chain.proceed(request);
        String url = request.url().toString();
        if (!NetworkState.hasNetwork(context)) {
            String cache = store.get(url);
            if (cache != null) return cached(request, url, cache);
            if (canShowEmptyCollection(request.url().encodedPath())) return cached(request, url, "[]");
            return chain.proceed(request);
        }
        try {
            Response response = chain.proceed(request);
            if (response.isSuccessful() && response.body() != null) {
                try {
                    String original = response.peekBody(2000001).string();
                    if (original.length() <= 2000000 && (original.startsWith("{") || original.startsWith("["))) {
                        store.put(url, original);
                        String merged = new OfflineMutationStore(context).apply(url, original);
                        if (!merged.equals(original)) {
                            response.body().close();
                            return response.newBuilder()
                                    .body(ResponseBody.create(
                                            MediaType.parse("application/json; charset=utf-8"), merged))
                                    .build();
                        }
                    }
                } catch (Exception ignored) {}
                return response;
            }
            if (response.code() >= 500) {
                String cache = store.get(url);
                if (cache != null) {
                    response.close();
                    return cached(request, url, cache);
                }
            }
            return response;
        } catch (IOException exception) {
            String cache = store.get(url);
            if (cache != null) return cached(request, url, cache);
            if (canShowEmptyCollection(request.url().encodedPath())) return cached(request, url, "[]");
            throw exception;
        }
    }

    private static boolean canShowEmptyCollection(String path) {
        return path.equals("/api/chats")
                || path.matches("/api/chats/[^/]+/messages")
                || path.matches("/api/posts/[^/]+/comments");
    }

    private Response cached(Request request, String url, String raw) {
        String json = new OfflineMutationStore(context).apply(url, raw);
        return new Response.Builder().request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200).message("Copia local")
                .header("X-Kchada-Offline", "true")
                .body(ResponseBody.create(MediaType.parse("application/json; charset=utf-8"), json))
                .build();
    }
}
