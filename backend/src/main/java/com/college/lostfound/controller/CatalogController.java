package com.college.lostfound.controller;

import com.college.lostfound.dto.Requests;
import com.college.lostfound.service.CatalogService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Storage locations, administrator directory, categories and application settings. */
@RestController
@RequestMapping("/api/admin")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    /* ---------------------------------------------------------- storage */
    @GetMapping("/storage")
    public Map<String, Object> storage(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String active) {
        return Map.of("locations", catalogService.listStorage(search, active));
    }

    @PostMapping("/storage")
    public Object createStorage(
            @Valid @RequestBody Requests.StorageRequest request, Authentication authentication) {
        return catalogService.createStorage(AuthController.adminId(authentication), request);
    }

    @GetMapping("/storage/{id}")
    public Object getStorage(@PathVariable String id) {
        return catalogService.getStorage(id);
    }

    @PutMapping("/storage/{id}")
    public Object updateStorage(
            @PathVariable Long id,
            @Valid @RequestBody Requests.StorageRequest request,
            Authentication authentication) {
        return catalogService.updateStorage(AuthController.adminId(authentication), id, request);
    }

    /* -------------------------------------------------------- directory */
    @GetMapping("/directory")
    public Map<String, Object> directory(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String department) {
        return catalogService.listDirectory(search, department);
    }

    @PostMapping("/directory")
    public Object createDirectory(
            @Valid @RequestBody Requests.DirectoryRequest request, Authentication authentication) {
        return catalogService.createDirectoryEntry(AuthController.adminId(authentication), request);
    }

    @GetMapping("/directory/{id}")
    public Object getDirectory(@PathVariable Long id) {
        return catalogService.getDirectoryEntry(id);
    }

    @PutMapping("/directory/{id}")
    public Object updateDirectory(
            @PathVariable Long id,
            @Valid @RequestBody Requests.DirectoryRequest request,
            Authentication authentication) {
        return catalogService.updateDirectoryEntry(
                AuthController.adminId(authentication), id, request);
    }

    @PutMapping("/directory/{id}/status")
    public Object directoryStatus(
            @PathVariable Long id,
            @Valid @RequestBody Requests.StatusRequest request,
            Authentication authentication) {
        return catalogService.setDirectoryStatus(
                AuthController.adminId(authentication), id, request.active());
    }

    @PostMapping("/directory/{id}/reassign-items")
    public Map<String, Object> reassign(
            @PathVariable Long id,
            @Valid @RequestBody Requests.ReassignRequest request,
            Authentication authentication) {
        return catalogService.reassignItems(
                AuthController.adminId(authentication), id, request.toAdminId());
    }

    /* ------------------------------------------------------- categories */
    @GetMapping("/categories")
    public Map<String, Object> categories() {
        return Map.of("categories", catalogService.listCategories());
    }

    @PostMapping("/categories")
    public Map<String, Object> createCategory(
            @Valid @RequestBody Requests.CategoryRequest request, Authentication authentication) {
        return catalogService.createCategory(AuthController.adminId(authentication), request);
    }

    @PutMapping("/categories/{id}")
    public Map<String, Object> updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody Requests.CategoryRequest request,
            Authentication authentication) {
        return catalogService.updateCategory(AuthController.adminId(authentication), id, request);
    }

    /* --------------------------------------------------------- settings */
    @GetMapping("/settings")
    public Map<String, Object> settings() {
        return catalogService.getSettings();
    }

    @PutMapping("/settings")
    public Map<String, Object> updateSettings(
            @Valid @RequestBody Requests.SettingsRequest request, Authentication authentication) {
        return catalogService.updateSettings(AuthController.adminId(authentication), request);
    }
}
