package com.kchada.KchadaApp.post;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.SetOptions;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/posts")
public class PostEditorController {

    private final Firestore firestore;

    public PostEditorController(Firestore firestore) {
        this.firestore = firestore;
    }

    private String identity(Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null
                || authentication.getName().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Debes iniciar sesión"
            );
        }

        return authentication.getName();
    }

    private DocumentReference reference(String id) {

        if (id == null
                || !id.matches("[A-Za-z0-9_-]{8,80}")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "ID de publicación inválido"
            );
        }

        return firestore.collection("posts").document(id);
    }

    private DocumentSnapshot owned(
            String id,
            String userId
    ) throws Exception {

        DocumentSnapshot document =
                reference(id).get().get();

        if (!document.exists()) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Publicación no encontrada"
            );
        }

        String owner = document.getString("ownerId");

        if (owner == null || owner.isBlank()) {
            owner = document.getString("authorId");
        }

        if (!userId.equals(owner)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Solo el vendedor puede modificar la publicación"
            );
        }

        if ("DELETED".equalsIgnoreCase(
                document.getString("status"))) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Publicación eliminada"
            );
        }

        return document;
    }

    private String text(
            Map<String, Object> body,
            String key
    ) {

        Object value = body == null
                ? null
                : body.get(key);

        return value instanceof String
                ? ((String) value).trim()
                : "";
    }

    private String required(
            Map<String, Object> body,
            String key,
            int limit
    ) {

        String value = text(body, key);

        if (value.isBlank() || value.length() > limit) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Campo inválido: " + key
            );
        }

        return value;
    }

    private List<String> photos(
            Map<String, Object> body
    ) {

        List<String> result = new ArrayList<>();

        Object source = body.get("imageUrls");

        if (source instanceof List<?> list) {

            if (list.size() > 3) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Máximo tres fotografías"
                );
            }

            for (Object item : list) {

                if (!(item instanceof String)) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "URL de fotografía inválida"
                    );
                }

                String url = ((String) item).trim();

                if (url.isEmpty()) {
                    continue;
                }

                if (!https(url) || result.contains(url)) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Las fotografías deben ser HTTPS y no repetirse"
                    );
                }

                result.add(url);
            }
        } else if (source != null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "imageUrls debe ser una lista"
            );
        }

        String cover = text(body, "imageUrl");

        if (result.isEmpty() && !cover.isEmpty()) {

            if (!https(cover)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "La fotografía debe usar HTTPS"
                );
            }

            result.add(cover);
        }

        return result;
    }

    private boolean https(String value) {

        if (value == null
                || value.isBlank()
                || value.length() > 700) {
            return false;
        }

        try {

            URI uri = URI.create(value);

            return "https".equalsIgnoreCase(
                    uri.getScheme()
            )
                    && uri.getHost() != null
                    && !uri.getHost().isBlank()
                    && uri.getUserInfo() == null
                    && uri.getRawFragment() == null;

        } catch (Exception exception) {

            return false;
        }
    }

    private BigDecimal price(
            Map<String, Object> body
    ) {

        BigDecimal result;

        try {

            Object raw = body.get("price");

            if (raw == null) {
                throw new IllegalArgumentException();
            }

            result = new BigDecimal(
                    String.valueOf(raw)
            ).setScale(
                    2,
                    RoundingMode.UNNECESSARY
            );

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Precio inválido"
            );
        }

        if (result.signum() < 0
                || result.compareTo(
                        new BigDecimal("9999999.00")
                ) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Precio fuera de rango"
            );
        }

        return result;
    }

    private Map<String, Object> fields(
            Map<String, Object> body
    ) {

        if (body == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Solicitud vacía"
            );
        }

        String title = required(body, "title", 100);

        String description = required(
                body,
                "description",
                1000
        );

        String category = required(
                body,
                "category",
                60
        );

        String condition = required(
                body,
                "condition",
                40
        );

        String department = required(
                body,
                "department",
                80
        );

        if (!"NEW".equalsIgnoreCase(condition)
                && !"USED".equalsIgnoreCase(condition)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Condición inválida"
            );
        }

        BigDecimal amount = price(body);

        long priceCents = amount
                .movePointRight(2)
                .longValueExact();

        List<String> urls = photos(body);

        Map<String, Object> changes = new HashMap<>();

        changes.put("title", title);
        changes.put("description", description);
        changes.put("category", category);

        changes.put(
                "condition",
                condition.toUpperCase()
        );

        changes.put("department", department);

        // Se conservan ambos formatos de precio para
        // compatibilidad con las distintas respuestas.
        changes.put("price", amount.doubleValue());
        changes.put("priceCents", priceCents);

        // Fotografías del editor nuevo.
        changes.put("imageUrls", urls);

        // Portada compatible con publicaciones anteriores.
        changes.put(
                "imageUrl",
                urls.isEmpty() ? null : urls.get(0)
        );

        // Fecha compatible con Firestore.
        changes.put("updatedAt", new Date());

        return changes;
    }

    private long version(DocumentSnapshot document) {

        Object value = document.get("version");

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        return 1L;
    }

    private Long requestedVersion(
            Map<String, Object> body
    ) {

        Object value = body == null
                ? null
                : body.get("baseVersion");

        if (value == null) {
            return null;
        }

        if (!(value instanceof Number)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "baseVersion debe ser numérico"
            );
        }

        return ((Number) value).longValue();
    }

    private void checkVersion(
            DocumentSnapshot document,
            Map<String, Object> body
    ) {

        Long expected = requestedVersion(body);

        if (expected != null
                && expected.longValue() != version(document)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La publicación fue modificada. Actualiza los datos"
            );
        }
    }

    @PostMapping("/editor")
    public Map<String, Object> create(
            @RequestBody Map<String, Object> body,
            Authentication authentication
    ) throws Exception {

        String uid = identity(authentication);

        Map<String, Object> changes = fields(body);

        String id = text(body, "id");

        if (id.isBlank()) {
            id = UUID.randomUUID().toString();
        }

        DocumentReference ref = reference(id);

        changes.put("id", id);
        changes.put("ownerId", uid);
        changes.put("authorId", uid);

        changes.put("status", "ACTIVE");
        changes.put("sold", false);

        // Contadores del backend original.
        changes.put("likeCount", 0L);
        changes.put("commentCount", 0L);
        changes.put("saveCount", 0L);

        // Campos de compatibilidad del Android nuevo.
        changes.put("likesCount", 0L);
        changes.put("commentsCount", 0L);
        changes.put("savesCount", 0L);

        changes.put("version", 1L);

        if (body.containsKey("latitude")) {
            changes.put(
                    "latitude",
                    body.get("latitude")
            );
        }

        if (body.containsKey("longitude")) {
            changes.put(
                    "longitude",
                    body.get("longitude")
            );
        }

        changes.put("createdAt", new Date());

        try {

            ref.create(changes).get();

        } catch (Exception exception) {

            DocumentSnapshot existing = ref.get().get();
            if (existing.exists()) {
                Map<String, Object> stored = existing.getData();
                if (stored != null
                        && uid.equals(existing.getString("ownerId"))
                        && changes.get("title").equals(stored.get("title"))
                        && changes.get("description").equals(stored.get("description"))) {
                    return stored;
                }
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "ID de publicación ya utilizado"
                );
            }

            throw exception;
        }

        return changes;
    }

    @PutMapping("/{id}/editor")
    public Map<String, Object> update(
            @PathVariable String id,
            @RequestBody Map<String, Object> body,
            Authentication authentication
    ) throws Exception {

        String userId = identity(authentication);

        // Validación original del propietario.
        DocumentSnapshot previous = owned(
                id,
                userId
        );

        checkVersion(previous, body);

        Map<String, Object> changes = fields(body);

        changes.put(
                "version",
                version(previous) + 1L
        );

        // Mantener el propietario, fecha de creación
        // y contadores anteriores.
        reference(id).set(
                changes,
                SetOptions.merge()
        ).get();

        Map<String, Object> result =
                new HashMap<>(previous.getData());

        result.putAll(changes);
        result.put("id", id);

        return result;
    }

    @PutMapping("/{id}/availability")
    public Map<String, Object> availability(
            @PathVariable String id,
            @RequestBody Map<String, Object> body,
            Authentication authentication
    ) throws Exception {

        String userId = identity(authentication);

        DocumentSnapshot previous = owned(
                id,
                userId
        );

        if (body == null
                || !(body.get("available") instanceof Boolean)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Enviar available=true o false"
            );
        }

        checkVersion(previous, body);

        boolean available =
                (Boolean) body.get("available");

        String status = available
                ? "ACTIVE"
                : "SOLD";

        Map<String, Object> changes = new HashMap<>();

        changes.put("status", status);
        changes.put("sold", !available);
        changes.put("updatedAt", new Date());

        changes.put(
                "version",
                version(previous) + 1L
        );

        reference(id).set(
                changes,
                SetOptions.merge()
        ).get();

        Map<String, Object> result =
                new HashMap<>();

        result.put("id", id);
        result.put("status", status);
        result.put("sold", !available);

        result.put(
                "version",
                changes.get("version")
        );

        return result;
    }
}