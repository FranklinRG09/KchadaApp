package com.kchada.KchadaApp.post;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/posts")
public class PostManagementController {
    private final PostService service;

    public PostManagementController(PostService service) {
        this.service = service;
    }

    @PatchMapping("/{postId}/management/sold")
    public Map<String, String> markSold(@PathVariable String postId, Authentication authentication) {
        PostResponse response = service.changeAvailability(postId, authentication.getName(), false, null);
        return Map.of("id", response.id(), "status", response.status().name());
    }

    @DeleteMapping("/{postId}/management")
    public ResponseEntity<Void> delete(@PathVariable String postId, Authentication authentication) {
        service.delete(postId, authentication.getName(), null);
        return ResponseEntity.noContent().build();
    }
}
