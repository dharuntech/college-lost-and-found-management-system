package com.college.lostfound.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Unit tests for the identifier and session helpers (no database required). */
class IdentifierTest {

    @Test
    void formatsAdministratorCode() {
        assertEquals("ADMIN-0007", PublicService.adminCode(7L));
        assertEquals("ADMIN-0001", PublicService.adminCode(1L));
    }

    @Test
    void sessionTokensAreStoredAsSha256Hashes() {
        String first = AuthService.sha256("sample-session-token");
        String second = AuthService.sha256("sample-session-token");
        String other = AuthService.sha256("another-session-token");

        assertEquals(64, first.length());
        assertEquals(first, second);
        assertNotEquals(first, other);
        assertTrue(first.matches("^[0-9a-f]{64}$"));
    }

    @Test
    void buildsPublicMediaUrls() {
        assertEquals("/api/media/abc.jpg", SubmissionService.mediaUrl("abc.jpg"));
        assertEquals(null, SubmissionService.mediaUrl(null));
    }
}
