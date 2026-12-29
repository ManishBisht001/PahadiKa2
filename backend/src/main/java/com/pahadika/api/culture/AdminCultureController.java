package com.pahadika.api.culture;

import static com.pahadika.api.culture.CultureDtos.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("@permissionAuthorizationService.has('culture.manage')")
public class AdminCultureController {
    private final CultureContentService content;
    public AdminCultureController(CultureContentService content) { this.content = content; }

    @GetMapping("/culture/categories")
    public List<Category> categories() { return content.cultureCategories(true); }
    @PostMapping("/culture/categories")
    public ResponseEntity<Category> createCategory(@Valid @RequestBody CategoryWrite body) { return created(content.saveCategory(null, body)); }
    @PutMapping("/culture/categories/{id}")
    public Category updateCategory(@PathVariable UUID id, @Valid @RequestBody CategoryWrite body) { return content.saveCategory(id, body); }
    @DeleteMapping("/culture/categories/{id}")
    public ResponseEntity<Void> deactivateCategory(@PathVariable UUID id) { content.deactivateCategory(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/culture/topics")
    public Page<Topic> topics(@RequestParam(required = false) String search, @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return content.topics(search, category, false, page, size, true);
    }
    @PostMapping("/culture/topics")
    public ResponseEntity<Topic> createTopic(@Valid @RequestBody TopicWrite body, JwtAuthenticationToken principal) { return created(content.saveTopic(null, body, actor(principal))); }
    @PutMapping("/culture/topics/{id}")
    public Topic updateTopic(@PathVariable UUID id, @Valid @RequestBody TopicWrite body, JwtAuthenticationToken principal) { return content.saveTopic(id, body, actor(principal)); }
    @DeleteMapping("/culture/topics/{id}")
    public ResponseEntity<Void> deactivateTopic(@PathVariable UUID id) { content.deactivateTopic(id); return ResponseEntity.noContent().build(); }

    @PostMapping("/culture/topics/simple")
    public ResponseEntity<Topic> createSimpleTopic(@Valid @RequestBody SimpleTopicWrite body, JwtAuthenticationToken principal) {
        return created(content.saveSimpleTopic(null, body, actor(principal)));
    }
    @PutMapping("/culture/topics/{id}/simple")
    public Topic updateSimpleTopic(@PathVariable UUID id, @Valid @RequestBody SimpleTopicWrite body, JwtAuthenticationToken principal) {
        return content.saveSimpleTopic(id, body, actor(principal));
    }

    @GetMapping("/culture/comparisons")
    public Page<Comparison> comparisons(@RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return content.comparisons(search, false, page, size, true);
    }
    @PostMapping("/culture/comparisons")
    public ResponseEntity<Comparison> createComparison(@Valid @RequestBody ComparisonWrite body, JwtAuthenticationToken principal) { return created(content.saveComparison(null, body, actor(principal))); }
    @PutMapping("/culture/comparisons/{id}")
    public Comparison updateComparison(@PathVariable UUID id, @Valid @RequestBody ComparisonWrite body, JwtAuthenticationToken principal) { return content.saveComparison(id, body, actor(principal)); }
    @DeleteMapping("/culture/comparisons/{id}")
    public ResponseEntity<Void> deactivateComparison(@PathVariable UUID id) { content.deactivateComparison(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/languages")
    public List<Language> languages() { return content.languages(true); }
    @PostMapping("/languages")
    public ResponseEntity<Language> createLanguage(@Valid @RequestBody LanguageWrite body) { return created(content.saveLanguage(null, body)); }
    @PutMapping("/languages/{id}")
    public Language updateLanguage(@PathVariable UUID id, @Valid @RequestBody LanguageWrite body) { return content.saveLanguage(id, body); }
    @DeleteMapping("/languages/{id}")
    public ResponseEntity<Void> deactivateLanguage(@PathVariable UUID id) { content.deactivateLanguage(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/language-categories")
    public List<LanguageCategory> languageCategories(@RequestParam(required = false) String language) { return content.languageCategories(language, true); }
    @PostMapping("/language-categories")
    public ResponseEntity<LanguageCategory> createLanguageCategory(@Valid @RequestBody LanguageCategoryWrite body) { return created(content.saveLanguageCategory(null, body)); }
    @PutMapping("/language-categories/{id}")
    public LanguageCategory updateLanguageCategory(@PathVariable UUID id, @Valid @RequestBody LanguageCategoryWrite body) { return content.saveLanguageCategory(id, body); }
    @DeleteMapping("/language-categories/{id}")
    public ResponseEntity<Void> deactivateLanguageCategory(@PathVariable UUID id) { content.deactivateLanguageCategory(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/language-lessons")
    public Page<Lesson> lessons(@RequestParam(required = false) String language, @RequestParam(required = false) String category,
            @RequestParam(required = false) String difficulty, @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return content.lessons(language, category, difficulty, search, false, page, size, true);
    }
    @PostMapping("/language-lessons")
    public ResponseEntity<Lesson> createLesson(@Valid @RequestBody SimpleLessonWrite body, JwtAuthenticationToken principal) { return created(content.saveLesson(null, body, actor(principal))); }
    @PutMapping("/language-lessons/{id}")
    public Lesson updateLesson(@PathVariable UUID id, @Valid @RequestBody SimpleLessonWrite body, JwtAuthenticationToken principal) { return content.saveLesson(id, body, actor(principal)); }
    @DeleteMapping("/language-lessons/{id}")
    public ResponseEntity<Void> deactivateLesson(@PathVariable UUID id) { content.deactivateLesson(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/story-categories")
    public List<StoryCategory> storyCategories() { return content.storyCategories(true); }
    @PostMapping("/story-categories")
    public ResponseEntity<StoryCategory> createStoryCategory(@Valid @RequestBody StoryCategoryWrite body) { return created(content.saveStoryCategory(null, body)); }
    @PutMapping("/story-categories/{id}")
    public StoryCategory updateStoryCategory(@PathVariable UUID id, @Valid @RequestBody StoryCategoryWrite body) { return content.saveStoryCategory(id, body); }
    @DeleteMapping("/story-categories/{id}")
    public ResponseEntity<Void> deactivateStoryCategory(@PathVariable UUID id) { content.deactivateStoryCategory(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/stories")
    public Page<Story> stories(@RequestParam(required = false) String search, @RequestParam(required = false) String category,
            @RequestParam(required = false) String language, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) { return content.stories(search, category, language, false, page, size, true); }
    @PostMapping("/stories")
    public ResponseEntity<Story> createStory(@Valid @RequestBody StoryWrite body, JwtAuthenticationToken principal) { return created(content.saveStory(null, body, actor(principal))); }
    @PutMapping("/stories/{id}")
    public Story updateStory(@PathVariable UUID id, @Valid @RequestBody StoryWrite body, JwtAuthenticationToken principal) { return content.saveStory(id, body, actor(principal)); }
    @DeleteMapping("/stories/{id}")
    public ResponseEntity<Void> deactivateStory(@PathVariable UUID id) { content.deactivateStory(id); return ResponseEntity.noContent().build(); }

    @PostMapping("/stories/simple")
    public ResponseEntity<Story> createSimpleStory(@Valid @RequestBody SimpleStoryWrite body, JwtAuthenticationToken principal) {
        return created(content.saveSimpleStory(null, body, actor(principal)));
    }
    @PutMapping("/stories/{id}/simple")
    public Story updateSimpleStory(@PathVariable UUID id, @Valid @RequestBody SimpleStoryWrite body, JwtAuthenticationToken principal) {
        return content.saveSimpleStory(id, body, actor(principal));
    }

    private static UUID actor(JwtAuthenticationToken principal) { return UUID.fromString(principal.getToken().getSubject()); }
    private static <T> ResponseEntity<T> created(T body) { return ResponseEntity.status(HttpStatus.CREATED).body(body); }
}
