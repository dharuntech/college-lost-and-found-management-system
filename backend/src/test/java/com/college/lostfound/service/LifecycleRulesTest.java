package com.college.lostfound.service;

import static org.junit.jupiter.api.Assertions.*;

import com.college.lostfound.exception.ApiException;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;

import javax.imageio.ImageIO;

class LifecycleRulesTest {
    private final LocalDate day = LocalDate.now().minusDays(2);
    private final LocalDateTime when = day.atTime(10, 30);

    @Test
    void receiptRequiresPhysicalConfirmationAndSensibleDate() {
        assertThrows(ApiException.class, () -> Rules.receipt(false, when, day));
        assertThrows(ApiException.class, () -> Rules.receipt(true, when.minusDays(1), day));
        assertThrows(ApiException.class, () -> Rules.receipt(true, when.plusDays(4), day));
        assertEquals(when, Rules.receipt(true, when, day));
    }

    @Test
    void handoverCannotPrecedeReceiptOrHappenInTheFuture() {
        assertThrows(ApiException.class, () -> Rules.handover(false, when, when));
        assertThrows(ApiException.class, () -> Rules.handover(true, when.minusMinutes(1), when));
        assertThrows(ApiException.class, () -> Rules.handover(true, when.plusWeeks(1), when));
        assertEquals(when.plusHours(1), Rules.handover(true, when.plusHours(1), when));
    }

    @Test
    void validatesDateRange() {
        assertThrows(ApiException.class, () -> Rules.dates("2025-06-01", "2025-05-31"));
        assertDoesNotThrow(() -> Rules.dates(null, "2025-06-01"));
    }

    @Test
    void validImageIsReencodedAndInvalidInputRejected() throws Exception {
        var buffer = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8, 9, BufferedImage.TYPE_INT_ARGB), "png", buffer);
        byte[] pixels = buffer.toByteArray();
        var png = new MockMultipartFile("images", "photo.png", "image/png", pixels);
        byte[] normalized = FileStorageService.normalizedPhoto(png);
        assertEquals(0xff, normalized[0] & 0xff);
        assertEquals(8, ImageIO.read(new ByteArrayInputStream(normalized)).getWidth());
        assertThrows(
                ApiException.class,
                () ->
                        FileStorageService.normalizedPhoto(
                                new MockMultipartFile(
                                        "images", "photo.jpg", "image/jpeg", pixels)));
        assertThrows(
                ApiException.class,
                () ->
                        FileStorageService.normalizedPhoto(
                                new MockMultipartFile(
                                        "images",
                                        "photo.png",
                                        "image/png",
                                        new byte[] {1, 2, 3, 4})));
    }

    @Test
    void enforcesBCryptByteLimit() {
        assertThrows(ApiException.class, () -> Rules.password("short"));
        assertThrows(ApiException.class, () -> Rules.password("é".repeat(40)));
    }
}
