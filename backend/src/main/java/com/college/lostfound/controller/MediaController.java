package com.college.lostfound.controller;

import com.college.lostfound.service.FileStorageService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class MediaController {
    private final FileStorageService files;
    private final JdbcTemplate jdbc;

    @GetMapping("/api/media/{filename}")
    public ResponseEntity<byte[]> media(@PathVariable String filename, Authentication auth) {
        boolean administrator =
                auth != null
                        && auth.isAuthenticated()
                        && auth.getAuthorities().stream()
                                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Disposition", "inline; filename=\"photograph.jpg\"")
                .body(files.read(filename, administrator));
    }

    @GetMapping("/api/media/lost-report/{filename}")
    public ResponseEntity<byte[]> lostReportMedia(@PathVariable String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Disposition", "inline; filename=\"lost-item.jpg\"")
                .body(files.readLostReportPhoto(filename));
    }

    @GetMapping("/api/health")
    public ResponseEntity<?> health() {
        try {
            jdbc.queryForObject("SELECT count(*) FROM item_categories", Long.class);
            return ResponseEntity.ok(Map.of("ok", true, "service", "campus-lost-found"));
        } catch (RuntimeException ex) {
            return ResponseEntity.status(503).body(Map.of("ok", false));
        }
    }
}
