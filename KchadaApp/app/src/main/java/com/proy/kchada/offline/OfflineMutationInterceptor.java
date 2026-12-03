package com.proy.kchada.offline;

import android.content.Context;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.time.Instant;

import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;

public final class OfflineMutationInterceptor implements Interceptor {
    private final Context context;

    public OfflineMutationInterceptor(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        String path = request.url().encodedPath();
        String method = request.method();
        if (!OfflineMutationStore.supported(method, path)) return chain.proceed(request);
        if (NetworkState.hasNetwork(context)) {
            try {
                return chain.proceed(request);
            } catch (IOException connectionError) {
                return queue(request, connectionError);
            }
        }
        return queue(request, new IOException("Sin conexión"));
    }

    private Response queue(Request request, IOException error) throws IOException {
        String data = "";
        if (request.body() != null) {
            Buffer buffer = new Buffer();
            request.body().writeTo(buffer);
            data = buffer.readUtf8();
        }
        OfflineMutationStore store = new OfflineMutationStore(context);
        JsonObject record = store.add(request.method(), request.url().encodedPath(), data);
        if (record == null) throw error;
        String responseJson = "{}";
        if (request.url().encodedPath().matches("/api/posts/[^/]+/comments")) {
            try {
                JsonObject comment = JsonParser.parseString(data).getAsJsonObject();
                JsonObject pending = new JsonObject();
                pending.addProperty("id", OfflineMutationStore.text(comment, "clientCommentId"));
                pending.addProperty("text", OfflineMutationStore.text(comment, "text"));
                pending.addProperty("createdAt", Instant.now().toString());
                pending.addProperty("authorName", "Tú · pendiente");
                pending.addProperty("pending", true);
                responseJson = pending.toString();
            } catch (Exception ignored) {}
        } else if ("/api/profile/me".equals(request.url().encodedPath())) {
            responseJson = data.isBlank() ? "{}" : data;
        } else if ("/api/chats".equals(request.url().encodedPath())
                && record.has("localChat")) {
            responseJson = record.getAsJsonObject("localChat").toString();
        }
        return new Response.Builder().request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(202).message("Guardado localmente, pendiente de sincronización")
                .header("X-Kchada-Queued", "true")
                .body(ResponseBody.create(MediaType.parse("application/json; charset=utf-8"), responseJson))
                .build();
    }
}
