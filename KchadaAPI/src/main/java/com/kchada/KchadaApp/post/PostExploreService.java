package com.kchada.KchadaApp.post;

import com.kchada.KchadaApp.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class PostExploreService {

    private final PostRepository postRepository;

    public PostExploreService(PostRepository postRepository) {
        this.postRepository = postRepository;
    }

    public List<PostResponse> explore(String category, String department, int limit) {
        if (limit < 1 || limit > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El límite debe estar entre 1 y 500");
        }

        List<PostResponse> results = new ArrayList<>();
        String after = null;
        while (results.size() < limit) {
            List<PostDocument> page = postRepository.findActive(50, after);
            if (page.isEmpty()) break;
            for (PostDocument post : page) {
                if (post.status() == PostStatus.DELETED) continue;
                if (category != null && !category.isBlank()
                        && !post.category().equalsIgnoreCase(category.trim())) continue;
                if (department != null && !department.isBlank()
                        && !post.department().equalsIgnoreCase(department.trim())) continue;
                results.add(PostResponse.fromDocument(post));
                if (results.size() == limit) break;
            }
            after = page.get(page.size() - 1).id();
            if (page.size() < 50) break;
        }
        return results;
    }
}
