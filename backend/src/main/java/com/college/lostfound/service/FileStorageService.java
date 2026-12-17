package com.college.lostfound.service;

import com.college.lostfound.entity.ItemImage;
import com.college.lostfound.exception.ApiException;
import com.college.lostfound.repository.ItemImageRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Only re-encoded image pixels are written. No uploaded file is ever served statically. */
@Service
public class FileStorageService {
    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final int HARD_CAP = 5;
    private final Path root;
    private final ItemImageRepository images;
    private final JdbcTemplate jdbc;

    public FileStorageService(
            @Value("${app.upload-dir}") String directory,
            ItemImageRepository images,
            JdbcTemplate jdbc)
            throws IOException {
        this.root =
                Files.createDirectories(Path.of(directory).toAbsolutePath().normalize())
                        .toRealPath();
        this.images = images;
        this.jdbc = jdbc;
    }

    public record Limits(int maxImagesPerSubmission, int maxImageSizeMb) {}

    public Limits limits() {
        Map<String, Integer> values = new HashMap<>();
        jdbc.query(
                "SELECT setting_key,setting_value FROM app_settings WHERE setting_key IN"
                    + " ('maxImageSizeMb','maxImagesPerSubmission')",
                row -> {
                    values.put(row.getString(1), row.getInt(2));
                });
        return new Limits(
                Math.max(1, Math.min(HARD_CAP, values.getOrDefault("maxImagesPerSubmission", 5))),
                Math.max(1, Math.min(10, values.getOrDefault("maxImageSizeMb", 5))));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void attach(
            Long itemId, Long submissionId, List<MultipartFile> files, boolean replacing) {
        Limits limits = limits();
        if (files == null
                || files.isEmpty()
                || files.stream().anyMatch(f -> f == null || f.isEmpty())) {
            throw ApiException.badRequest("Attach at least one photograph of the item.");
        }
        long existing = itemId == null ? 0 : images.countByItemId(itemId);
        if (replacing
                ? files.size() != 1
                : existing + files.size() > limits.maxImagesPerSubmission()) {
            throw ApiException.badRequest(
                    replacing
                            ? "Select one replacement photograph."
                            : "You can attach up to "
                                    + limits.maxImagesPerSubmission()
                                    + " photographs.");
        }
        for (MultipartFile file : files) {
            if (file.getSize() > (long) limits.maxImageSizeMb() * 1024 * 1024) {
                throw ApiException.badRequest(
                        "Each photograph must be no larger than "
                                + limits.maxImageSizeMb()
                                + " MB.");
            }
            byte[] data = normalizedPhoto(file);
            String name = UUID.randomUUID() + ".jpg";
            Path path = path(name);
            try {
                Files.write(path, data, StandardOpenOption.CREATE_NEW);
            } catch (IOException ex) {
                throw new IllegalStateException("Unable to persist a photograph.", ex);
            }
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            if (status == STATUS_ROLLED_BACK) remove(path);
                        }
                    });
            ItemImage image = new ItemImage();
            image.setItemId(itemId);
            image.setSubmissionId(submissionId);
            image.setFilePath(name);
            image.setOriginalFilename(cleanName(file.getOriginalFilename()));
            image.setMimeType("image/jpeg");
            image.setFileSize(data.length);
            images.save(image);
        }
        images.flush();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void detach(Long itemId, Long imageId, boolean replacing) {
        ItemImage image =
                images.findByIdAndItemId(imageId, itemId)
                        .orElseThrow(
                                () -> ApiException.notFound("Photograph not found for this item."));
        if (!replacing && images.countByItemId(itemId) <= 1) {
            throw ApiException.conflict(
                    "Each item needs a photograph. Replace the last one instead of removing it.");
        }
        if (image.getSubmissionId() != null) {
            // A submitted original stays in the private submission history.
            image.setItemId(null);
            images.saveAndFlush(image);
        } else {
            images.delete(image);
            images.flush();
            if (!image.getFilePath().startsWith("seed-")) {
                Path path = path(image.getFilePath());
                TransactionSynchronizationManager.registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                remove(path);
                            }
                        });
            }
        }
    }

    private void remove(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            log.warn("Unable to remove an unreferenced photograph.");
        }
    }

    /** Persist a single re-encoded ID card photograph for an admin return record. */
    @Transactional(propagation = Propagation.MANDATORY)
    public String storeReturnIdCard(MultipartFile file) {
        if (file == null || file.isEmpty()) return "";
        Limits limits = limits();
        if (file.getSize() > (long) limits.maxImageSizeMb() * 1024 * 1024) {
            throw ApiException.badRequest(
                    "ID card photograph must be no larger than "
                            + limits.maxImageSizeMb()
                            + " MB.");
        }
        byte[] data = normalizedPhoto(file);
        String name = UUID.randomUUID() + ".jpg";
        Path path = path(name);
        try {
            Files.write(path, data, StandardOpenOption.CREATE_NEW);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to persist ID card photograph.", ex);
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) remove(path);
                    }
                });
        return name;
    }

    @Transactional(readOnly = true)
    public byte[] readReturnIdCard(String name) {
        Path file = path(name);
        Integer count =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM return_records WHERE id_card_photo_path = ?",
                        Integer.class,
                        name);
        if (count == null || count == 0) throw ApiException.notFound("ID card photo unavailable.");
        try {
            if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                return Files.readAllBytes(file);
        } catch (IOException ex) {
            log.warn("A referenced ID card image could not be read.");
        }
        throw ApiException.notFound("ID card photo unavailable.");
    }

    /** Persist a single re-encoded lost-report photograph. */
    @Transactional(propagation = Propagation.MANDATORY)
    public String storeLostReportPhoto(MultipartFile file) {
        return storeReturnIdCard(file);
    }

    @Transactional(readOnly = true)
    public byte[] readLostReportPhoto(String name) {
        Path file = path(name);
        Integer count =
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM lost_item_reports WHERE photo_path = ?",
                        Integer.class,
                        name);
        if (count == null || count == 0) throw ApiException.notFound("Photo unavailable.");
        try {
            if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                return Files.readAllBytes(file);
        } catch (IOException ex) {
            log.warn("A referenced lost-report image could not be read.");
        }
        throw ApiException.notFound("Photo unavailable.");
    }

    /** Enforce a current database association even for someone with a previously valid URL. */
    @Transactional(readOnly = true)
    public byte[] read(String name, boolean administrator) {
        Path file = path(name);
        Integer count =
                jdbc.queryForObject(
                        """
SELECT COUNT(*) FROM item_images f
LEFT JOIN found_items i ON i.id=f.item_id
LEFT JOIN admin_users a ON a.id=i.responsible_admin_id
LEFT JOIN admin_profiles p ON p.admin_user_id=a.id
WHERE f.file_path=? AND (? OR (i.status='AVAILABLE' AND a.active=1 AND p.public_contact_enabled=1))
""",
                        Integer.class,
                        name,
                        administrator);
        if (count == null || count == 0) throw ApiException.notFound("Photo unavailable.");
        try {
            if (name.startsWith("seed-")) {
                return new ClassPathResource("demo/" + name).getContentAsByteArray();
            }
            if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                return Files.readAllBytes(file);
        } catch (IOException ex) {
            log.warn("A referenced image could not be read.");
        }
        throw ApiException.notFound("Photo unavailable.");
    }

    private Path path(String name) {
        if (name == null || !name.matches("(?:seed-\\d{1,3}|[0-9a-f-]{36})\\.jpg"))
            throw ApiException.notFound("Photo unavailable.");
        Path result = root.resolve(name).normalize();
        if (!result.getParent().equals(root)) throw ApiException.notFound("Photo unavailable.");
        return result;
    }

    static byte[] normalizedPhoto(MultipartFile file) {
        String filename = Objects.toString(file.getOriginalFilename(), "").toLowerCase(Locale.ROOT);
        String type = Objects.toString(file.getContentType(), "").toLowerCase(Locale.ROOT);
        String expected =
                filename.endsWith(".webp")
                        ? "webp"
                        : filename.endsWith(".png")
                                ? "png"
                                : (filename.endsWith(".jpeg") || filename.endsWith(".jpg"))
                                        ? "jpeg"
                                        : "";
        if (expected.isEmpty()
                || !(type.equals("image/" + expected)
                        || (expected.equals("jpeg") && type.equals("image/jpg")))) {
            throw ApiException.badRequest(
                    "Choose a JPG, JPEG, PNG or WEBP photograph with a matching file type.");
        }
        try (var stream = file.getInputStream();
                var in = new MemoryCacheImageInputStream(stream)) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IOException("No image reader");
            ImageReader reader = readers.next();
            try {
                if (!expected.equalsIgnoreCase(reader.getFormatName()))
                    throw new IOException("File type mismatch");
                reader.setInput(in, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w < 1 || h < 1 || w > 12000 || h > 12000 || (long) w * h > 25000000L) {
                    throw ApiException.badRequest("Use a photo no larger than 25 megapixels.");
                }
                BufferedImage original = reader.read(0);
                double scale = Math.min(1d, 2200d / Math.max(w, h));
                int width = Math.max(1, (int) (w * scale)), height = Math.max(1, (int) (h * scale));
                BufferedImage clean = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = clean.createGraphics();
                try {
                    g.setRenderingHint(
                            RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.drawImage(original, 0, 0, width, height, Color.WHITE, null);
                } finally {
                    g.dispose();
                    original.flush();
                }
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                if (!ImageIO.write(clean, "jpg", output))
                    throw new IOException("Missing JPEG encoder");
                clean.flush();
                return output.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw ApiException.badRequest(
                    "One photograph could not be decoded. Choose a valid JPG, JPEG, PNG or WEBP"
                        + " file.");
        }
    }

    private static String cleanName(String name) {
        String safe = Objects.toString(name, "photograph").replaceAll("[^A-Za-z0-9._-]", "_");
        return safe.substring(0, Math.min(safe.length(), 180));
    }
}
