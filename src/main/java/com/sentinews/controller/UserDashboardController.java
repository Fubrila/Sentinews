package com.sentinews.controller;

import com.sentinews.dto.ArticleDTO;
import com.sentinews.dto.ArticleReadingProgressDTO;
import com.sentinews.dto.FeedResponse;
import com.sentinews.dto.MessageResponse;
import com.sentinews.dto.PreferencesRequest;
import com.sentinews.dto.ReadingTimeRequest;
import com.sentinews.service.UserDashboardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserDashboardController {

    private final UserDashboardService userDashboardService;

    @GetMapping("/feed")
    public ResponseEntity<FeedResponse> feed(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String sentiment,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(
                userDashboardService.getFeed(authentication.getName(), page, size, topic, sentiment, search)
        );
    }

    @GetMapping("/articles/{id}")
    public ResponseEntity<ArticleDTO> article(Authentication authentication, @PathVariable Long id) {
        return ResponseEntity.ok(userDashboardService.getArticle(authentication.getName(), id));
    }

    @PostMapping("/save/{articleId}")
    public ResponseEntity<MessageResponse> save(Authentication authentication, @PathVariable Long articleId) {
        userDashboardService.saveArticle(authentication.getName(), articleId);
        return ResponseEntity.ok(new MessageResponse("Article saved"));
    }

    @DeleteMapping("/save/{articleId}")
    public ResponseEntity<MessageResponse> remove(Authentication authentication, @PathVariable Long articleId) {
        userDashboardService.removeSavedArticle(authentication.getName(), articleId);
        return ResponseEntity.ok(new MessageResponse("Article removed"));
    }

    @GetMapping("/saved")
    public ResponseEntity<List<ArticleDTO>> saved(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "6") int size
    ) {
        return ResponseEntity.ok(userDashboardService.getSaved(authentication.getName(), page, size));
    }

    @PostMapping("/view/{articleId}")
    public ResponseEntity<MessageResponse> view(Authentication authentication, @PathVariable Long articleId) {
        userDashboardService.recordView(authentication.getName(), articleId);
        return ResponseEntity.ok(new MessageResponse("View recorded"));
    }

    @GetMapping("/articles/{id}/reading-progress")
    public ResponseEntity<ArticleReadingProgressDTO> readingProgress(Authentication authentication, @PathVariable Long id) {
        return ResponseEntity.ok(userDashboardService.getReadingProgress(authentication.getName(), id));
    }

    @PostMapping("/articles/{id}/reading-progress")
    public ResponseEntity<ArticleReadingProgressDTO> addReadingProgress(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody ReadingTimeRequest request
    ) {
        return ResponseEntity.ok(userDashboardService.addReadingTime(authentication.getName(), id, request));
    }

    @GetMapping("/preferences")
    public ResponseEntity<Map<String, Object>> preferences(Authentication authentication) {
        return ResponseEntity.ok(userDashboardService.getPreferences(authentication.getName()));
    }

    @PutMapping("/preferences")
    public ResponseEntity<Map<String, Object>> updatePreferences(
            Authentication authentication,
            @Valid @RequestBody PreferencesRequest request
    ) {
        return ResponseEntity.ok(userDashboardService.updatePreferences(authentication.getName(), request));
    }
}
