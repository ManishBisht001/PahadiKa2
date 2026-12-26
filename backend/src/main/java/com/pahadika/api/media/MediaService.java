package com.pahadika.api.media;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.identity.IdentityService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MediaService {
    private final JdbcTemplate jdbc; private final MediaStorage storage; private final long maxBytes; private final long maxPixels;
    public MediaService(JdbcTemplate jdbc, MediaStorage storage,
            @Value("${pahadika.media.max-image-bytes}") long maxBytes,
            @Value("${pahadika.media.max-image-pixels}") long maxPixels) {
        this.jdbc = jdbc; this.storage = storage; this.maxBytes = maxBytes; this.maxPixels = maxPixels;
    }

    @Transactional
    public UUID uploadProfileImage(UUID ownerId, MultipartFile upload) {
        return uploadImage(ownerId, upload, "PROFILE_IMAGE", true);
    }

    @Transactional
    public UUID uploadPhoto(UUID ownerId, MultipartFile upload) {
        return uploadImage(ownerId, upload, "CONTENT_PHOTO", false);
    }

    private UUID uploadImage(UUID ownerId, MultipartFile upload, String mediaKind, boolean updateProfile) {
        if (upload == null || upload.isEmpty()) throw invalid("Choose an image file to upload.");
        if (upload.getSize() > maxBytes) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "MEDIA_TOO_LARGE", "The image exceeds the configured upload size limit.");
        String filename = safeName(upload.getOriginalFilename());
        String extension = extension(filename);
        String mime = upload.getContentType() == null ? "" : upload.getContentType().toLowerCase(Locale.ROOT);
        String expectedMime = extension.equals("png") ? "image/png" : "image/jpeg";
        if (!(extension.equals("png") || extension.equals("jpg") || extension.equals("jpeg")) || !mime.equals(expectedMime)) {
            throw invalid("Upload a JPEG or PNG image with a matching filename and content type.");
        }
        try {
            byte[] bytes = upload.getBytes();
            if (bytes.length == 0 || bytes.length > maxBytes) throw invalid("The image is empty or exceeds the configured size limit.");
            boolean actualPng = bytes.length > 8 && (bytes[0] & 255) == 137 && bytes[1] == 80 && bytes[2] == 78 && bytes[3] == 71;
            boolean actualJpeg = bytes.length > 3 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216 && (bytes[2] & 255) == 255;
            if ((expectedMime.equals("image/png") && !actualPng) || (expectedMime.equals("image/jpeg") && !actualJpeg)) throw invalid("The file content does not match its image type.");
            BufferedImage decoded;
            int width;
            int height;
            try (ImageInputStream imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                if (imageInput == null) throw invalid("The file content is not a supported JPEG or PNG image.");
                var readers = ImageIO.getImageReaders(imageInput);
                if (!readers.hasNext()) throw invalid("The file content is not a supported JPEG or PNG image.");
                ImageReader reader = readers.next();
                try {
                    reader.setInput(imageInput, true, true);
                    width = reader.getWidth(0);
                    height = reader.getHeight(0);
                    if (width <= 0 || height <= 0 || (long) width * height > maxPixels) {
                        throw invalid("The image exceeds the configured pixel limit.");
                    }
                    decoded = reader.read(0);
                } finally { reader.dispose(); }
            } catch (IOException exception) {
                throw invalid("The image could not be decoded safely.");
            }
            if (decoded == null) throw invalid("The image could not be decoded.");
            ByteArrayOutputStream sanitizedOutput = new ByteArrayOutputStream();
            String outputFormat = expectedMime.equals("image/png") ? "png" : "jpg";
            if (!ImageIO.write(decoded, outputFormat, sanitizedOutput)) throw invalid("The image could not be safely re-encoded.");
            bytes = sanitizedOutput.toByteArray();
            if (bytes.length > maxBytes) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "MEDIA_TOO_LARGE", "The image exceeds the configured upload size limit after validation.");
            UUID mediaId = UUID.randomUUID(); String key = UUID.randomUUID() + (expectedMime.equals("image/png") ? ".png" : ".jpg");
            storage.store(key, new ByteArrayInputStream(bytes));
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            try {
                jdbc.update("INSERT INTO media_assets(id,owner_id,storage_key,original_filename,content_type,byte_size,sha256,media_kind,publication_state,width,height) VALUES (?,?,?,?,?,?,?,?, 'PRIVATE',?,?)",
                        mediaId, ownerId, key, filename, expectedMime, bytes.length, digest, mediaKind, width, height);
                if (updateProfile) jdbc.update("UPDATE users SET profile_image_media_id=?,updated_at=now() WHERE id=?", mediaId, ownerId);
            } catch (RuntimeException exception) {
                try { storage.delete(key); } catch (IOException cleanupFailure) { exception.addSuppressed(cleanupFailure); }
                throw exception;
            }
            return mediaId;
        } catch (IOException | java.security.NoSuchAlgorithmException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "MEDIA_STORAGE_FAILED", "The image could not be stored.");
        }
    }

    public MediaContent read(UUID id, UUID viewerId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT storage_key,content_type,publication_state,owner_id FROM media_assets WHERE id=?", id);
        if (rows.isEmpty()) throw notFound();
        Map<String, Object> row = rows.getFirst();
        boolean publiclyVisible = "PUBLIC".equals(row.get("publication_state"));
        UUID owner = (UUID) row.get("owner_id");
        if (!publiclyVisible && (viewerId == null || !viewerId.equals(owner))) throw notFound();
        try (var stream = storage.open((String) row.get("storage_key"))) {
            return new MediaContent(stream.readAllBytes(), (String) row.get("content_type"), publiclyVisible);
        } catch (IOException exception) { throw notFound(); }
    }

    private static String safeName(String input) {
        String name = input == null ? "upload" : input.replace('\\', '/').substring(input.replace('\\', '/').lastIndexOf('/') + 1)
                .replaceAll("[\\p{Cntrl}]", "_").trim();
        if (name.isBlank()) name = "upload";
        return name.substring(0, Math.min(255, name.length()));
    }
    private static String extension(String name) { int dot = name.lastIndexOf('.'); return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT); }
    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MEDIA", message); }
    private static ApiException notFound() { return new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "The requested media was not found."); }
    public record MediaContent(byte[] bytes, String mimeType, boolean publicAsset) { }
}
