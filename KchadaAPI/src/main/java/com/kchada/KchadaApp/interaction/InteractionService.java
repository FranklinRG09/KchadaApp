package com.kchada.KchadaApp.interaction;

import com.kchada.KchadaApp.common.ApiException;
import com.kchada.KchadaApp.common.SocialEvent;
import com.kchada.KchadaApp.post.PostDocument;
import com.kchada.KchadaApp.post.PostRepository;
import com.kchada.KchadaApp.post.PostResponse;
import com.kchada.KchadaApp.user.UserRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class InteractionService {

    private final InteractionRepository repository;
    private final PostRepository postRepository;
    private final ApplicationEventPublisher publisher;
    private final UserRepository userRepository;

    public InteractionService(
            InteractionRepository repository,
            PostRepository postRepository,
            ApplicationEventPublisher publisher,
            UserRepository userRepository
    ) {

        this.repository = repository;
        this.postRepository = postRepository;
        this.publisher = publisher;
        this.userRepository = userRepository;
    }

    public Map<String, Boolean> like(
            String postId,
            String userId,
            boolean enabled
    ) {

        boolean wasLiked =
                repository.hasLike(postId, userId);

        boolean liked = repository.setLike(
                postId,
                userId,
                enabled
        );

        if (liked && !wasLiked) {

            PostDocument post = requirePost(postId);

            if (!post.ownerId().equals(userId)) {

                publisher.publishEvent(
                        new SocialEvent(
                                SocialEvent.Type.POST_LIKED,
                                userId,
                                post.ownerId(),
                                postId
                        )
                );
            }
        }

        return Map.of("liked", liked);
    }

    public Map<String, Boolean> save(
            String postId,
            String userId,
            boolean enabled
    ) {

        boolean saved = repository.setSaved(
                postId,
                userId,
                enabled
        );

        return Map.of("saved", saved);
    }

    public Map<String, Boolean> myState(
            String postId,
            String userId
    ) {

        requirePost(postId);

        return Map.of(
                "liked",
                repository.hasLike(postId, userId),
                "saved",
                repository.hasSaved(postId, userId)
        );
    }

    public List<PostResponse> savedPosts(
            String userId,
            int limit
    ) {

        validateLimit(limit);

        return repository.findSaved(userId, limit);
    }

    public CommentResponse comment(
            String postId,
            String userId,
            CommentRequest request
    ) {

        requirePost(postId);

        if (request == null
                || request.text() == null
                || request.text().isBlank()) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "El comentario no puede estar vacío"
            );
        }

        String text = request.text().trim();

        if (text.length() > 500) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Máximo 500 caracteres"
            );
        }

        CommentResponse created =
                repository.createComment(
                        postId,
                        userId,
                        text,
                        request.clientCommentId()
                );

        PostDocument post = requirePost(postId);

        if (!post.ownerId().equals(userId)) {

            publisher.publishEvent(
                    new SocialEvent(
                            SocialEvent.Type.POST_COMMENTED,
                            userId,
                            post.ownerId(),
                            postId
                    )
            );
        }

        String authorName = resolveAuthorName(userId);

        return withAuthorName(
                created,
                authorName
        );
    }

    public List<CommentResponse> comments(
            String postId,
            int limit
    ) {

        validateLimit(limit);

        List<CommentResponse> original =
                repository.findComments(
                        postId,
                        limit
                );

        Map<String, String> nameCache =
                new HashMap<>();

        List<CommentResponse> result =
                new ArrayList<>(original.size());

        for (CommentResponse comment : original) {

            String authorId = comment.authorId();

            String authorName;

            if (authorId == null || authorId.isBlank()) {

                authorName = "Usuario";

            } else {

                authorName = nameCache.computeIfAbsent(
                        authorId,
                        this::resolveAuthorName
                );
            }

            result.add(
                    withAuthorName(
                            comment,
                            authorName
                    )
            );
        }

        return result;
    }

    private String resolveAuthorName(String userId) {

        if (userId == null || userId.isBlank()) {
            return "Usuario";
        }

        return userRepository
                .findPublicNameById(userId)
                .orElse("Usuario");
    }

    private CommentResponse withAuthorName(
            CommentResponse comment,
            String authorName
    ) {

        return new CommentResponse(
                comment.id(),
                comment.postId(),
                comment.authorId(),
                comment.text(),
                comment.createdAt(),
                authorName
        );
    }

    public void deleteComment(
            String postId,
            String commentId,
            String userId
    ) {

        repository.deleteComment(
                postId,
                commentId,
                userId
        );
    }

    private PostDocument requirePost(String postId) {

        return postRepository.findById(postId)
                .filter(
                        post -> post.status()
                                != com.kchada.KchadaApp.post.PostStatus.DELETED
                )
                .orElseThrow(
                        () -> new ApiException(
                                HttpStatus.NOT_FOUND,
                                "Publicación no encontrada"
                        )
                );
    }

    private void validateLimit(int limit) {

        if (limit < 1 || limit > 50) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "El límite debe estar entre 1 y 50"
            );
        }
    }
}
