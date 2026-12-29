package com.pahadika.api.community;

import static com.pahadika.api.community.CommunityDtos.*;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/community/categories")
@PreAuthorize("@permissionAuthorizationService.has('content.manage')")
public class AdminCommunityCategoryController {
    private final CommunityService community;

    public AdminCommunityCategoryController(CommunityService community) { this.community = community; }

    @GetMapping
    public List<CommunityCategory> list() { return community.categories(true); }

    @PostMapping
    public ResponseEntity<CommunityCategory> create(@Valid @RequestBody CommunityCategoryWrite body) {
        CommunityCategory saved = community.saveCategory(null, body);
        return ResponseEntity.created(URI.create("/api/v1/admin/community/categories/" + saved.id())).body(saved);
    }

    @PutMapping("/{id}")
    public CommunityCategory update(@PathVariable UUID id, @Valid @RequestBody CommunityCategoryWrite body) {
        return community.saveCategory(id, body);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
        community.deactivateCategory(id);
        return ResponseEntity.noContent().build();
    }
}
