package com.college.lostfound.controller;

import com.college.lostfound.dto.AdminViews;
import com.college.lostfound.dto.Requests;
import com.college.lostfound.service.InventoryService;

import jakarta.validation.Valid;

import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Inventory, custody, storage movement, photograph and return endpoints. */
@RestController
@RequestMapping("/api/admin/items")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String itemCode,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String adminId,
            @RequestParam(required = false) String storageLocationId,
            @RequestParam(required = false) String dateFrom,
            @RequestParam(required = false) String dateTo,
            @RequestParam(defaultValue = "false") boolean inCustody,
            @RequestParam(defaultValue = "newest") String sort) {
        AdminViews.PageResult<AdminViews.ItemAdminView> result =
                inventoryService.list(
                        Math.max(page, 1),
                        Math.min(Math.max(pageSize, 1), 50),
                        search,
                        itemCode,
                        status,
                        PublicController.parseLong(categoryId),
                        PublicController.parseLong(adminId),
                        PublicController.parseLong(storageLocationId),
                        dateFrom,
                        dateTo,
                        sort,
                        inCustody);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", result.getItems());
        body.put("page", result.getPage());
        body.put("pageSize", result.getPageSize());
        body.put("total", result.getTotal());
        body.put("totalPages", result.getTotalPages());
        return body;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminViews.ItemAdminView create(
            @Valid @RequestPart("item") Requests.ItemRequest request,
            @RequestParam(value = "images", required = false) List<MultipartFile> images,
            Authentication authentication) {
        return inventoryService.create(AuthController.adminId(authentication), request, images);
    }

    @GetMapping("/{id}")
    public AdminViews.ItemAdminView get(@PathVariable String id) {
        return inventoryService.get(id);
    }

    @PutMapping("/{id}")
    public AdminViews.ItemAdminView update(
            @PathVariable Long id,
            @Valid @RequestBody Requests.ItemRequest request,
            Authentication authentication) {
        return inventoryService.update(AuthController.adminId(authentication), id, request);
    }

    @PostMapping("/{id}/publish")
    public AdminViews.ItemAdminView publish(@PathVariable Long id, Authentication authentication) {
        return inventoryService.changeStatus(AuthController.adminId(authentication), id, "publish");
    }

    @PostMapping("/{id}/unpublish")
    public AdminViews.ItemAdminView unpublish(
            @PathVariable Long id, Authentication authentication) {
        return inventoryService.changeStatus(
                AuthController.adminId(authentication), id, "unpublish");
    }

    @PostMapping("/{id}/archive")
    public AdminViews.ItemAdminView archive(@PathVariable Long id, Authentication authentication) {
        return inventoryService.changeStatus(AuthController.adminId(authentication), id, "archive");
    }

    @PostMapping("/{id}/move")
    public AdminViews.ItemAdminView move(
            @PathVariable Long id,
            @Valid @RequestBody Requests.MoveRequest request,
            Authentication authentication) {
        return inventoryService.move(AuthController.adminId(authentication), id, request);
    }

    @PostMapping(value = "/{id}/return", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminViews.ReturnResult markReturned(
            @PathVariable Long id,
            @Valid @ModelAttribute Requests.ReturnItemRequest request,
            @RequestParam(value = "idCardPhoto", required = false) MultipartFile idCardPhoto,
            Authentication authentication) {
        return inventoryService.markReturned(
                AuthController.adminId(authentication), id, request, idCardPhoto);
    }

    @GetMapping("/return-id-card/{filename}")
    public ResponseEntity<byte[]> returnIdCard(@PathVariable String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Disposition", "inline; filename=\"id-card.jpg\"")
                .body(inventoryService.readReturnIdCard(filename));
    }

    @GetMapping("/{id}/history")
    public AdminViews.ItemHistoryView history(@PathVariable Long id) {
        return inventoryService.history(id);
    }

    @PostMapping(value = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminViews.ItemAdminView addImages(
            @PathVariable Long id,
            @RequestParam(required = false) Long replaceId,
            @RequestParam(value = "images", required = false) List<MultipartFile> images,
            Authentication authentication) {
        return inventoryService.addImages(
                AuthController.adminId(authentication), id, images, replaceId);
    }

    @DeleteMapping("/{id}/images/{imageId}")
    public AdminViews.ItemAdminView deleteImage(
            @PathVariable Long id, @PathVariable Long imageId, Authentication authentication) {
        return inventoryService.deleteImage(AuthController.adminId(authentication), id, imageId);
    }
}
