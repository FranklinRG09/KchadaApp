package com.kchada.KchadaApp.profile;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.SetOptions;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final Firestore firestore;

    public ProfileController(Firestore firestore) {
        this.firestore = firestore;
    }

    private String identity(Authentication authentication) {

        if (authentication == null
                || authentication.getName() == null
                || authentication.getName().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED
            );
        }

        return authentication.getName();
    }

    private DocumentSnapshot snapshot(
            DocumentReference reference
    ) {

        try {
            return reference.get().get();

        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo consultar Firestore",
                    exception
            );
        }
    }

    private DocumentSnapshot userDocument(String id) {

        if (id == null
                || id.isBlank()
                || id.contains("/")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Usuario inválido"
            );
        }

        DocumentSnapshot user = snapshot(
                firestore.collection("users").document(id)
        );

        if (!user.exists()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Usuario no encontrado"
            );
        }

        return user;
    }

    private String optionalString(
            DocumentSnapshot document,
            String field
    ) {

        if (document == null || !document.exists()) {
            return "";
        }

        Object value = document.get(field);

        return value instanceof String
                ? ((String) value).trim()
                : "";
    }

    private String getFullName(DocumentSnapshot user) {

        String fullName = optionalString(
                user,
                "fullName"
        );

        if (fullName.isBlank()) {

            String first = optionalString(user, "name");
            String last = optionalString(user, "lastName");

            fullName = (first + " " + last).trim();
        }

        return fullName.isBlank()
                ? "Usuario Kchada"
                : fullName;
    }

    private long countRelations(
            String userId,
            String collection
    ) {

        try {

            return firestore.collection("users")
                    .document(userId)
                    .collection(collection)
                    .get()
                    .get()
                    .size();

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudieron consultar las relaciones",
                    exception
            );
        }
    }

    private List<Map<String, Object>> ownedPosts(
            String userId
    ) {

        try {

            List<QueryDocumentSnapshot> documents =
                    firestore.collection("posts")
                            .whereEqualTo("ownerId", userId)
                            .get()
                            .get()
                            .getDocuments();

            List<QueryDocumentSnapshot> filtered =
                    new ArrayList<>();

            for (QueryDocumentSnapshot document : documents) {

                String status = optionalString(
                        document,
                        "status"
                );

                if ("ACTIVE".equalsIgnoreCase(status)
                        || "SOLD".equalsIgnoreCase(status)) {

                    filtered.add(document);
                }
            }

            filtered.sort(
                    Comparator.comparing(
                            QueryDocumentSnapshot::getCreateTime,
                            Comparator.nullsLast(
                                    Comparator.naturalOrder()
                            )
                    ).reversed()
            );

            List<Map<String, Object>> posts =
                    new ArrayList<>();

            for (QueryDocumentSnapshot document : filtered) {

                Map<String, Object> item =
                        new HashMap<>();

                for (Map.Entry<String, Object> field
                        : document.getData().entrySet()) {

                    Object value = field.getValue();

                    if (value instanceof Timestamp timestamp) {

                        value = timestamp.toDate()
                                .toInstant()
                                .toString();
                    }

                    item.put(field.getKey(), value);
                }

                item.put("id", document.getId());
                posts.add(item);
            }

            return posts;

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudieron consultar las publicaciones",
                    exception
            );
        }
    }

    @GetMapping("/me")
    public Map<String, Object> myProfile(
            Authentication authentication
    ) {

        return getProfile(
                identity(authentication),
                authentication
        );
    }

    @GetMapping("/{id}")
    public Map<String, Object> getProfile(
            @PathVariable String id,
            Authentication authentication
    ) {

        String viewerId = identity(authentication);

        DocumentSnapshot user = userDocument(id);

        DocumentSnapshot profile = snapshot(
                firestore.collection("profiles")
                        .document(id)
        );

        Map<String, Object> result =
                new HashMap<>();

        result.put("userId", id);

        result.put(
                "fullName",
                getFullName(user)
        );

        result.put(
                "bio",
                optionalString(profile, "bio")
        );

        result.put(
                "department",
                optionalString(profile, "department")
        );

        result.put(
                "photoUrl",
                optionalString(profile, "photoUrl")
        );

        result.put(
                "postsCount",
                ownedPosts(id).size()
        );

        result.put(
                "followersCount",
                countRelations(id, "followers")
        );

        result.put(
                "followingCount",
                countRelations(id, "following")
        );

        boolean ownProfile = viewerId.equals(id);

        result.put("me", ownProfile);

        boolean following = !ownProfile
                && snapshot(
                        firestore.collection("users")
                                .document(id)
                                .collection("followers")
                                .document(viewerId)
                ).exists();

        result.put("following", following);

        if (ownProfile) {
            result.put(
                    "email",
                    optionalString(user, "email")
            );
        }

        return result;
    }

    @GetMapping("/{id}/posts")
    public List<Map<String, Object>> getPosts(
            @PathVariable String id,
            Authentication authentication
    ) {

        identity(authentication);
        userDocument(id);

        return ownedPosts(id);
    }

    @PutMapping("/me")
    public Map<String, Object> updateProfile(
            @RequestBody Map<String, Object> request,
            Authentication authentication
    ) {

        String userId = identity(authentication);

        userDocument(userId);

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Solicitud inválida"
            );
        }

        String fullName = string(
                request.get("fullName")
        );

        String bio = string(
                request.get("bio")
        );

        String department = string(
                request.get("department")
        );

        String photoUrl = string(
                request.get("photoUrl")
        );

        if (fullName.isBlank()
                || fullName.length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El nombre debe tener entre 1 y 100 caracteres"
            );
        }

        if (bio.length() > 250) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La biografía no puede superar 250 caracteres"
            );
        }

        if (department.isBlank()
                || department.length() > 80) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Selecciona un departamento válido"
            );
        }

        if (photoUrl.length() > 700
                || (!photoUrl.isBlank()
                && !validHttps(photoUrl))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La fotografía debe utilizar una URL HTTPS válida"
            );
        }

        try {

            DocumentReference userReference =
                    firestore.collection("users")
                            .document(userId);

            DocumentReference profileReference =
                    firestore.collection("profiles")
                            .document(userId);

            Map<String, Object> userChanges =
                    new HashMap<>();

            userChanges.put("fullName", fullName);

            Map<String, Object> profileChanges =
                    new HashMap<>();

            profileChanges.put("bio", bio);
            profileChanges.put("department", department);
            profileChanges.put("photoUrl", photoUrl);

            var batch = firestore.batch();

            batch.update(
                    userReference,
                    userChanges
            );

            batch.set(
                    profileReference,
                    profileChanges,
                    SetOptions.merge()
            );

            batch.commit().get();

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo actualizar el perfil",
                    exception
            );
        }

        return getProfile(
                userId,
                authentication
        );
    }

    @PutMapping("/{id}/follow")
    public Map<String, Object> follow(
            @PathVariable String id,
            @RequestBody Map<String, Object> request,
            Authentication authentication
    ) {

        String followerId = identity(authentication);

        userDocument(id);
        userDocument(followerId);

        if (id.equals(followerId)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No puedes seguir tu propio perfil"
            );
        }

        if (request == null
                || !(request.get("follow") instanceof Boolean)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debes enviar follow=true o follow=false"
            );
        }

        boolean follow =
                (Boolean) request.get("follow");

        DocumentReference followerReference =
                firestore.collection("users")
                        .document(id)
                        .collection("followers")
                        .document(followerId);

        DocumentReference followingReference =
                firestore.collection("users")
                        .document(followerId)
                        .collection("following")
                        .document(id);

        try {

            var batch = firestore.batch();

            if (follow) {

                Timestamp now = Timestamp.now();

                Map<String, Object> followerData =
                        new HashMap<>();

                followerData.put("userId", followerId);
                followerData.put("createdAt", now);

                Map<String, Object> followingData =
                        new HashMap<>();

                followingData.put("userId", id);
                followingData.put("createdAt", now);

                batch.set(
                        followerReference,
                        followerData
                );

                batch.set(
                        followingReference,
                        followingData
                );

            } else {

                batch.delete(followerReference);
                batch.delete(followingReference);
            }

            batch.commit().get();

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo actualizar el seguimiento",
                    exception
            );
        }

        return getProfile(
                id,
                authentication
        );
    }

    private String string(Object value) {

        return value instanceof String
                ? ((String) value).trim()
                : "";
    }

    private boolean validHttps(String value) {

        try {

            URI uri = URI.create(value.trim());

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
}
