package com.kchada.KchadaApp.post;

import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import com.google.cloud.firestore.SetOptions;

import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.function.UnaryOperator;

@Repository
public class PostRepository {

    private final Firestore firestore;

    public PostRepository(Firestore firestore) {
        this.firestore = firestore;
    }

    public void create(PostDocument post) {
        DocumentReference ref = firestore.collection("posts").document(post.id());
        await(ref.create(post.toMap()));
    }

    public Optional<PostDocument> findById(String id) {
        DocumentSnapshot snapshot = await(firestore.collection("posts").document(id).get());
        return Optional.ofNullable(PostDocument.fromSnapshot(snapshot));
    }

    public List<PostDocument> findVisible() {
        return loadVisible();
    }

    public List<PostDocument> findActive(int limit, String after) {
        if (limit < 1 || limit > 50) {
            throw new IllegalArgumentException("El límite debe estar entre 1 y 50");
        }

        List<PostDocument> visible = loadVisible();
        if (after == null || after.isBlank()) {
            return visible.subList(0, Math.min(limit, visible.size()));
        }

        int cursorIndex = -1;
        for (int i = 0; i < visible.size(); i++) {
            if (visible.get(i).id().equals(after)) {
                cursorIndex = i;
                break;
            }
        }
        if (cursorIndex < 0) {
            throw new IllegalArgumentException("Cursor de paginación inválido");
        }
        int start = cursorIndex + 1;
        return visible.subList(start, Math.min(start + limit, visible.size()));
    }

    public List<PostDocument> findByOwner(String ownerId, int limit) {
        if (limit < 1 || limit > 50) {
            throw new IllegalArgumentException("El límite debe estar entre 1 y 50");
        }
        List<PostDocument> posts = new ArrayList<>();
        QuerySnapshot result = await(firestore.collection("posts")
                .whereEqualTo("ownerId", ownerId).get());
        for (QueryDocumentSnapshot doc : result.getDocuments()) {
            PostDocument post = PostDocument.fromSnapshot(doc);
            if (post != null && (post.status() == PostStatus.ACTIVE
                    || post.status() == PostStatus.SOLD)) posts.add(post);
        }
        posts.sort(ORDER);
        return posts.subList(0, Math.min(limit, posts.size()));
    }

    private static final Comparator<PostDocument> ORDER =
            Comparator.comparing(PostDocument::createdAt)
                    .reversed().thenComparing(PostDocument::id);

    private List<PostDocument> loadVisible() {
        QuerySnapshot result = await(firestore.collection("posts").get());
        List<PostDocument> posts = new ArrayList<>();
        for (QueryDocumentSnapshot doc : result.getDocuments()) {
            PostDocument post = PostDocument.fromSnapshot(doc);
            if (post != null && (post.status() == PostStatus.ACTIVE
                    || post.status() == PostStatus.SOLD)) posts.add(post);
        }
        posts.sort(ORDER);
        return posts;
    }

    public MutationResult mutate(String id, String ownerId,
            Long baseVersion, UnaryOperator<PostDocument> operation) {
        DocumentReference ref = firestore.collection("posts").document(id);
        return await(firestore.runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(ref).get();
            if (!snapshot.exists()) return new MutationResult(MutationCode.NOT_FOUND, null);
            PostDocument current = PostDocument.fromSnapshot(snapshot);
            if (current == null || current.status() == PostStatus.DELETED)
                return new MutationResult(MutationCode.NOT_FOUND, null);
            if (!current.ownerId().equals(ownerId))
                return new MutationResult(MutationCode.FORBIDDEN, null);
            if (baseVersion != null && current.version() != baseVersion)
                return new MutationResult(MutationCode.CONFLICT, null);
            PostDocument updated = operation.apply(current);
            transaction.set(ref, updated.toMap(), SetOptions.merge());
            return new MutationResult(MutationCode.SUCCESS, updated);
        }));
    }

    private <T> T await(ApiFuture<T> future) {
        try {
            return future.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Operación interrumpida", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Error de comunicación con Firestore", exception.getCause());
        }
    }

    public enum MutationCode { SUCCESS, NOT_FOUND, FORBIDDEN, CONFLICT }
    public record MutationResult(MutationCode code, PostDocument post) {}
}