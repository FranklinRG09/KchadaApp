package com.kchada.KchadaApp.post;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    private String identity(Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null
                || authentication.getName().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Debes iniciar sesión para realizar esta operación"
            );
        }

        return authentication.getName();
    }

    private String validatePostId(String id) {

        if (id == null
                || !id.matches("[A-Za-z0-9_-]{8,80}")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Identificador de publicación inválido"
            );
        }

        return id;
    }

    private String validateOwnerId(String ownerId) {

        if (ownerId == null
                || ownerId.isBlank()
                || ownerId.contains("/")
                || ownerId.length() > 200) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Identificador del propietario inválido"
            );
        }

        return ownerId;
    }

    private int validateLimit(int limit) {

        if (limit < 1 || limit > 50) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El límite debe estar entre 1 y 50"
            );
        }

        return limit;
    }

    private PostRequest validateRequest(PostRequest request) {

        if (request == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Los datos de la publicación son obligatorios"
            );
        }

        return request;
    }

    @PostMapping
    public ResponseEntity<PostResponse> create(
            Authentication authentication,
            @Valid @RequestBody PostRequest request
    ) {

        String ownerId = identity(authentication);

        PostRequest validRequest = validateRequest(request);

        PostResponse response = postService.create(
                ownerId,
                validRequest
        );

        URI location = URI.create(
                "/api/posts/" + response.id()
        );

        return ResponseEntity
                .created(location)
                .body(response);
    }

    @GetMapping
    public ResponseEntity<List<PostResponse>> findAll(
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) String after
    ) {

        int validatedLimit = validateLimit(limit);

        String cursor = after;

        if (cursor != null && cursor.isBlank()) {
            cursor = null;
        }

        List<PostResponse> publications =
                postService.findActive(
                        validatedLimit,
                        cursor
                );

        return ResponseEntity.ok(publications);
    }

    @GetMapping("/owner/{ownerId}")
    public ResponseEntity<List<PostResponse>> findByOwner(
            @PathVariable String ownerId,
            @RequestParam(defaultValue = "20") int limit
    ) {

        String validatedOwnerId = validateOwnerId(ownerId);

        int validatedLimit = validateLimit(limit);

        List<PostResponse> publications =
                postService.findByOwner(
                        validatedOwnerId,
                        validatedLimit
                );

        return ResponseEntity.ok(publications);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PostResponse> findById(
            @PathVariable String id
    ) {

        String postId = validatePostId(id);

        PostResponse response = postService.findById(
                postId
        );

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<PostResponse> update(
            @PathVariable String id,
            Authentication authentication,
            @Valid @RequestBody PostRequest request
    ) {

        String postId = validatePostId(id);

        String ownerId = identity(authentication);

        PostRequest validRequest = validateRequest(request);

        PostResponse response = postService.update(
                postId,
                ownerId,
                validRequest
        );

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<PostResponse> changeStatus(
            @PathVariable String id,
            Authentication authentication,
            @Valid @RequestBody PostStatusRequest request
    ) {

        String postId = validatePostId(id);

        String ownerId = identity(authentication);

        if (request == null || request.status() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debes especificar un estado válido"
            );
        }

        if (request.status() == PostStatus.DELETED) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Para eliminar utiliza el endpoint DELETE"
            );
        }

        PostResponse response = postService.changeStatus(
                postId,
                ownerId,
                request
        );

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable String id,
            @RequestParam(required = false) Long baseVersion,
            Authentication authentication
    ) {

        String postId = validatePostId(id);

        String ownerId = identity(authentication);

        if (baseVersion != null && baseVersion < 1) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La versión de la publicación es inválida"
            );
        }

        postService.delete(
                postId,
                ownerId,
                baseVersion
        );

        return ResponseEntity.noContent().build();
    }
}