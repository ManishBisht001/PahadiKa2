package com.pahadika.api.culture;

import static com.pahadika.api.culture.CultureDtos.*;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class CultureController {
    private final CultureContentService content;
    public CultureController(CultureContentService content) { this.content = content; }

    @GetMapping("/culture/categories")
    public List<Category> cultureCategories() { return content.cultureCategories(false); }
    @GetMapping("/culture/topics")
    public Page<Topic> topics(@RequestParam(required = false) String search, @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "false") boolean featured, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) { return content.topics(search, category, featured, page, size, false); }
    @GetMapping("/culture/topics/{slug}")
    public Topic topic(@PathVariable String slug) { return content.topic(slug, false); }
    @GetMapping("/culture/comparisons")
    public Page<Comparison> comparisons(@RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean featured, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) { return content.comparisons(search, featured, page, size, false); }
    @GetMapping("/culture/comparisons/{slug}")
    public Comparison comparison(@PathVariable String slug) { return content.comparison(slug, false); }

    @GetMapping("/languages")
    public List<Language> languages() { return content.languages(false); }
    @GetMapping("/languages/{languageSlug}")
    public Language language(@PathVariable String languageSlug) { return content.language(languageSlug, false); }
    @GetMapping("/languages/{languageSlug}/categories")
    public List<LanguageCategory> languageCategories(@PathVariable String languageSlug) { return content.languageCategories(languageSlug, false); }
    @GetMapping("/languages/{languageSlug}/lessons")
    public Page<Lesson> lessons(@PathVariable String languageSlug, @RequestParam(required = false) String category,
            @RequestParam(required = false) String difficulty, @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean featured, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return content.lessons(languageSlug, category, difficulty, search, featured, page, size, false);
    }
    @GetMapping("/languages/{languageSlug}/lessons/{lessonSlug}")
    public Lesson lesson(@PathVariable String languageSlug, @PathVariable String lessonSlug) { return content.lesson(languageSlug, lessonSlug, false); }

    @GetMapping("/stories/categories")
    public List<StoryCategory> storyCategories() { return content.storyCategories(false); }
    @GetMapping("/stories")
    public Page<Story> stories(@RequestParam(required = false) String search, @RequestParam(required = false) String category,
            @RequestParam(required = false) String language, @RequestParam(defaultValue = "false") boolean featured,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return content.stories(search, category, language, featured, page, size, false);
    }
    @GetMapping("/stories/{slug}")
    public Story story(@PathVariable String slug) { return content.story(slug, false); }
}
