package com.kchada.KchadaApp.post;

import com.kchada.KchadaApp.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class PostExploreService {
    private final PostRepository postRepository;

    public PostExploreService(PostRepository postRepository) {
        this.postRepository = postRepository;
    }

    public List<PostResponse> explore(String category, String department, String search, int limit) {
        if (limit < 1 || limit > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "El límite debe estar entre 1 y 500");
        }
        if (search != null && search.length() > 150) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La búsqueda no debe exceder 150 caracteres");
        }
        String normalizedSearch = normalize(search);
        String[] words = normalizedSearch.isBlank() ? new String[0] : normalizedSearch.split("\\s+");
        List<RankedPost> matches = new ArrayList<>();
        for (PostDocument post : postRepository.findVisible()) {
            if (category != null && !category.isBlank()
                    && !normalize(post.category()).equals(normalize(category))) continue;
            if (department != null && !department.isBlank()
                    && !normalize(post.department()).equals(normalize(department))) continue;
            String title = normalize(post.title());
            String description = normalize(post.description());
            String content = title + " " + description + " "
                    + normalize(post.category()) + " " + normalize(post.department());
            boolean match = true;
            for (String word : words) {
                if (!content.contains(word)) {
                    match = false;
                    break;
                }
            }
            if (!match) continue;
            int score = words.length == 0 ? 0 : (title.equals(normalizedSearch) ? 4
                    : title.startsWith(normalizedSearch) ? 3 : title.contains(normalizedSearch) ? 2 : 1);
            matches.add(new RankedPost(post, score));
        }
        if (words.length > 0) {
            matches.sort(Comparator.comparingInt(RankedPost::score).reversed()
                    .thenComparing((a,b) -> b.post().createdAt().compareTo(a.post().createdAt())));
        }
        List<PostResponse> result = new ArrayList<>();
        for (RankedPost item : matches) {
            result.add(PostResponse.fromDocument(item.post()));
            if (result.size() >= limit) break;
        }
        return result;
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String lower = Normalizer.normalize(value.toLowerCase(Locale.ROOT).trim(), Normalizer.Form.NFD);
        return lower.replaceAll("\\p{M}+", "").replaceAll("\\s+", " ");
    }

    private record RankedPost(PostDocument post, int score) {}
}
