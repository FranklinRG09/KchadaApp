package com.kchada.KchadaApp.chat;

import jakarta.annotation.PreDestroy;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/chats")
public class ChatStreamController {
    private final Map<String, Map<String, SseEmitter>> listeners = new ConcurrentHashMap<>();
    private final ScheduledExecutorService keepAlive = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "kchada-chat-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    public ChatStreamController() {
        keepAlive.scheduleAtFixedRate(() -> {
            for (Map.Entry<String, Map<String, SseEmitter>> user : listeners.entrySet()) {
                for (Map.Entry<String, SseEmitter> entry : user.getValue().entrySet()) {
                    send(user.getKey(), entry.getKey(), entry.getValue(), "heartbeat", "ok");
                }
            }
        }, 25, 25, TimeUnit.SECONDS);
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(Authentication auth) {
        String userId = auth.getName();
        String connectionId = UUID.randomUUID().toString();
        SseEmitter emitter = new SseEmitter(0L);
        listeners.computeIfAbsent(userId, value -> new ConcurrentHashMap<>())
                .put(connectionId, emitter);
        Runnable cleanup = () -> remove(userId, connectionId);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());
        send(userId, connectionId, emitter, "connected", "ready");
        return ResponseEntity.ok()
                .header("X-Accel-Buffering", "no")
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(emitter);
    }

    @EventListener
    public void onMessage(ChatMessageSentEvent event) {
        sendToUser(event.senderId(), event.chatId());
        if (!event.senderId().equals(event.recipientId())) {
            sendToUser(event.recipientId(), event.chatId());
        }
    }

    private void sendToUser(String userId, String chatId) {
        Map<String, SseEmitter> subscribers = listeners.get(userId);
        if (subscribers == null) return;
        for (Map.Entry<String, SseEmitter> entry : subscribers.entrySet()) {
            send(userId, entry.getKey(), entry.getValue(), "message", chatId);
        }
    }

    private void send(String userId, String id, SseEmitter emitter, String event, String data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException error) {
            remove(userId, id);
            emitter.complete();
        }
    }

    private void remove(String userId, String id) {
        Map<String, SseEmitter> connections = listeners.get(userId);
        if (connections != null) {
            connections.remove(id);
            if (connections.isEmpty()) listeners.remove(userId, connections);
        }
    }

    @PreDestroy
    public void shutdown() {
        keepAlive.shutdownNow();
        for (Map<String, SseEmitter> byUser : listeners.values()) {
            for (SseEmitter emitter : byUser.values()) emitter.complete();
        }
        listeners.clear();
    }
}
