package com.pahadika.api.media;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.identity.IdentityService;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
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
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MediaService {
    private static final int MAX_IMAGE_DIMENSION = 2560;
    private final JdbcTemplate jdbc; private final MediaStorage storage; private final long maxBytes; private final long maxPixels; private final long maxAudioBytes; private final long maxVideoBytes;
    public MediaService(JdbcTemplate jdbc, MediaStorage storage,
            @Value("${pahadika.media.max-image-bytes}") long maxBytes,
            @Value("${pahadika.media.max-image-pixels}") long maxPixels,
            @Value("${pahadika.media.max-audio-bytes}") long maxAudioBytes,
            @Value("${pahadika.media.max-video-bytes}") long maxVideoBytes) {
        this.jdbc = jdbc; this.storage = storage; this.maxBytes = maxBytes; this.maxPixels = maxPixels;
        this.maxAudioBytes = maxAudioBytes; this.maxVideoBytes = maxVideoBytes;
    }

    @Transactional
    public UUID uploadProfileImage(UUID ownerId, MultipartFile upload) {
        return uploadImage(ownerId, upload, "PROFILE_IMAGE", true);
    }

    @Transactional
    public UUID uploadPhoto(UUID ownerId, MultipartFile upload) {
        return uploadImage(ownerId, upload, "CONTENT_PHOTO", false);
    }

    @Transactional
    public UploadedCommunityMedia uploadCommunityMedia(UUID ownerId, MultipartFile upload) {
        if (upload == null || upload.isEmpty()) throw invalid("Choose a photo or video to upload.");
        String filename = safeName(upload.getOriginalFilename());
        String extension = extension(filename);
        if (extension.equals("jpg") || extension.equals("jpeg") || extension.equals("png")) {
            return new UploadedCommunityMedia(uploadImage(ownerId, upload, "COMMUNITY_PHOTO", false), "PHOTO");
        }
        if (extension.equals("mp4") || extension.equals("m4v") || extension.equals("webm")) {
            String canonicalExtension = extension.equals("webm") ? "webm" : "mp4";
            return new UploadedCommunityMedia(uploadVideo(ownerId, upload, filename, canonicalExtension, "COMMUNITY_VIDEO", maxVideoBytes), "VIDEO");
        }
        throw invalid("Upload a JPEG, PNG, MP4, or WebM community file.");
    }

    @Transactional
    public UUID uploadLocationVideo(UUID ownerId, MultipartFile upload) {
        if (upload == null || upload.isEmpty()) throw invalid("Choose a video file to upload.");
        String filename = safeName(upload.getOriginalFilename());
        String extension = extension(filename);
        if (extension.equals("m4v")) extension = "mp4";
        if (!extension.equals("mp4") && !extension.equals("webm")) throw invalid("Upload an MP4 or WebM video.");
        return uploadVideo(ownerId, upload, filename, extension, "LOCATION_VIDEO", maxVideoBytes);
    }

    private UUID uploadVideo(UUID ownerId, MultipartFile upload, String filename, String extension, String mediaKind, long byteLimit) {
        if (upload.getSize() > byteLimit) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "MEDIA_TOO_LARGE", "The video exceeds the configured upload size limit.");
        String expectedMime = extension.equals("mp4") ? "video/mp4" : "video/webm";
        String suppliedMime = normalizeMediaMime(upload.getContentType());
        if (!suppliedMime.isEmpty() && !"application/octet-stream".equals(suppliedMime) && !expectedMime.equals(suppliedMime)) {
            throw invalid("The selected video extension and content type do not match. Choose an MP4 or WebM file.");
        }
        try {
            byte[] bytes = upload.getBytes();
            if (bytes.length == 0 || bytes.length > byteLimit || !validVideoSignature(bytes, extension)) {
                throw invalid("The file content does not match its video type.");
            }
            UUID mediaId = UUID.randomUUID();
            String key = UUID.randomUUID() + "." + extension;
            storage.store(key, new ByteArrayInputStream(bytes));
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            try {
                jdbc.update("INSERT INTO media_assets(id,owner_id,storage_key,original_filename,content_type,byte_size,sha256,media_kind,publication_state,width,height) VALUES (?,?,?,?,?,?,?,?,'PRIVATE',NULL,NULL)",
                        mediaId, ownerId, key, filename, expectedMime, bytes.length, digest, mediaKind);
            } catch (RuntimeException exception) {
                try { storage.delete(key); } catch (IOException cleanupFailure) { exception.addSuppressed(cleanupFailure); }
                throw exception;
            }
            return mediaId;
        } catch (IOException | java.security.NoSuchAlgorithmException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "MEDIA_STORAGE_FAILED", "The video could not be stored.");
        }
    }

    private static boolean validVideoSignature(byte[] bytes, String extension) {
        if (extension.equals("mp4")) {
            return bytes.length >= 12 && bytes[4] == 'f' && bytes[5] == 't' && bytes[6] == 'y' && bytes[7] == 'p';
        }
        return bytes.length >= 4 && (bytes[0] & 255) == 0x1a && (bytes[1] & 255) == 0x45
                && (bytes[2] & 255) == 0xdf && (bytes[3] & 255) == 0xa3;
    }

    @Transactional
    public UUID uploadLessonAudio(UUID ownerId, MultipartFile upload) {
        if (upload == null || upload.isEmpty()) throw invalid("Choose an audio file to upload.");
        if (upload.getSize() > maxAudioBytes) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "MEDIA_TOO_LARGE", "The audio exceeds the configured upload size limit.");
        String filename = safeName(upload.getOriginalFilename());
        String extension = communityAudioExtension(filename, upload.getContentType());
        String expectedMime = communityAudioMime(extension);
        String suppliedMime = normalizeAudioMime(upload.getContentType());
        if (expectedMime.isEmpty() || (!suppliedMime.isEmpty() && !"application/octet-stream".equals(suppliedMime) && !expectedMime.equals(suppliedMime))) {
            throw invalid("Choose an MP3, M4A, OGG, WAV, or WebM audio file with a matching file type.");
        }
        if (extension(filename).isBlank() || "bin".equals(extension(filename))) filename = filename + "." + extension;
        try {
            byte[] bytes = upload.getBytes();
            if (bytes.length == 0 || bytes.length > maxAudioBytes || !validAudioSignature(bytes, extension)) throw invalid("The file content does not match its audio type.");
            UUID mediaId = UUID.randomUUID();
            String key = UUID.randomUUID() + "." + extension;
            storage.store(key, new ByteArrayInputStream(bytes));
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            try {
                jdbc.update("INSERT INTO media_assets(id,owner_id,storage_key,original_filename,content_type,byte_size,sha256,media_kind,publication_state,width,height) VALUES (?,?,?,?,?,?,?,'LESSON_AUDIO','PRIVATE',NULL,NULL)",
                        mediaId, ownerId, key, filename, expectedMime, bytes.length, digest);
            } catch (RuntimeException exception) {
                try { storage.delete(key); } catch (IOException cleanupFailure) { exception.addSuppressed(cleanupFailure); }
                throw exception;
            }
            return mediaId;
        } catch (IOException | java.security.NoSuchAlgorithmException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "MEDIA_STORAGE_FAILED", "The audio could not be stored.");
        }
    }

    @Transactional
    public UUID uploadCommunityStoryAudio(UUID ownerId, MultipartFile upload) {
        if (upload == null || upload.isEmpty()) throw invalid("Choose an audio recording to upload.");
        if (upload.getSize() > maxAudioBytes) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "MEDIA_TOO_LARGE", "The audio exceeds the configured upload size limit.");
        String originalFilename = safeName(upload.getOriginalFilename());
        String extension = communityAudioExtension(originalFilename, upload.getContentType());
        String expectedMime = communityAudioMime(extension);
        String suppliedMime = normalizeAudioMime(upload.getContentType());
        if (expectedMime.isEmpty() || (!suppliedMime.isEmpty() && !"application/octet-stream".equals(suppliedMime) && !expectedMime.equals(suppliedMime))) {
            throw invalid("Choose an MP3, M4A, OGG, WAV, or WebM audio recording with a matching file type.");
        }
        String filename = extension(originalFilename).isBlank() ? originalFilename + "." + extension : originalFilename;
        try {
            byte[] bytes = upload.getBytes();
            if (bytes.length == 0 || bytes.length > maxAudioBytes || !validAudioSignature(bytes, extension)) throw invalid("The file content does not match its audio type.");
            UUID mediaId = UUID.randomUUID();
            String key = UUID.randomUUID() + "." + extension;
            storage.store(key, new ByteArrayInputStream(bytes));
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            try {
                jdbc.update("INSERT INTO media_assets(id,owner_id,storage_key,original_filename,content_type,byte_size,sha256,media_kind,publication_state,width,height) VALUES (?,?,?,?,?,?,?,'COMMUNITY_AUDIO','PRIVATE',NULL,NULL)",
                        mediaId, ownerId, key, filename, expectedMime, bytes.length, digest);
            } catch (RuntimeException exception) {
                try { storage.delete(key); } catch (IOException cleanupFailure) { exception.addSuppressed(cleanupFailure); }
                throw exception;
            }
            return mediaId;
        } catch (IOException | java.security.NoSuchAlgorithmException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "MEDIA_STORAGE_FAILED", "The audio could not be stored.");
        }
    }

    private static String communityAudioExtension(String filename, String contentType) {
        String extension = extension(filename);
        String mime = normalizeAudioMime(contentType);
        if (extension.isBlank() || "bin".equals(extension)) {
            extension = switch (mime) {
                case "audio/mpeg", "audio/mp3" -> "mp3";
                case "audio/mp4" -> "m4a";
                case "audio/ogg", "application/ogg" -> "ogg";
                case "audio/wav", "audio/x-wav", "audio/wave" -> "wav";
                case "audio/webm" -> "webm";
                default -> "";
            };
        }
        return switch (extension) {
            case "mp3" -> "mp3";
            case "m4a", "mp4" -> "m4a";
            case "ogg", "oga" -> "ogg";
            case "wav", "wave" -> "wav";
            case "webm" -> "webm";
            default -> "";
        };
    }

    private static String communityAudioMime(String extension) {
        return switch (extension) {
            case "mp3" -> "audio/mpeg";
            case "m4a" -> "audio/mp4";
            case "ogg" -> "audio/ogg";
            case "wav" -> "audio/wav";
            case "webm" -> "audio/webm";
            default -> "";
        };
    }

    private static String normalizeAudioMime(String contentType) {
        if (contentType == null || contentType.isBlank()) return "";
        String mime = contentType.toLowerCase(Locale.ROOT).split(";", 2)[0].trim();
        return switch (mime) {
            case "audio/x-wav", "audio/wave", "audio/vnd.wave", "audio/x-pn-wav" -> "audio/wav";
            case "audio/mp3", "audio/x-mp3" -> "audio/mpeg";
            case "audio/x-m4a" -> "audio/mp4";
            case "application/ogg", "audio/x-ogg" -> "audio/ogg";
            default -> mime;
        };
    }

    private static String normalizeMediaMime(String contentType) {
        if (contentType == null || contentType.isBlank()) return "";
        return contentType.toLowerCase(Locale.ROOT).split(";", 2)[0].trim();
    }

    private static boolean validAudioSignature(byte[] bytes, String extension) {
        return switch (extension) {
            case "mp3" -> bytes.length >= 3 && ((bytes[0] == 'I' && bytes[1] == 'D' && bytes[2] == '3')
                    || ((bytes[0] & 255) == 255 && (bytes[1] & 0xe0) == 0xe0));
            case "ogg" -> bytes.length >= 4 && bytes[0] == 'O' && bytes[1] == 'g' && bytes[2] == 'g' && bytes[3] == 'S';
            case "wav" -> bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'A' && bytes[10] == 'V' && bytes[11] == 'E';
            case "webm" -> bytes.length >= 4 && (bytes[0] & 255) == 0x1a && (bytes[1] & 255) == 0x45
                    && (bytes[2] & 255) == 0xdf && (bytes[3] & 255) == 0xa3;
            case "m4a" -> bytes.length >= 12 && bytes[4] == 'f' && bytes[5] == 't' && bytes[6] == 'y' && bytes[7] == 'p';
            default -> false;
        };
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
                    int sample = Math.max(1, (int) Math.ceil((double) Math.max(width, height) / MAX_IMAGE_DIMENSION));
                    var readParameters = reader.getDefaultReadParam();
                    if (sample > 1) readParameters.setSourceSubsampling(sample, sample, 0, 0);
                    decoded = reader.read(0, readParameters);
                } finally { reader.dispose(); }
            } catch (IOException exception) {
                throw invalid("The image could not be decoded safely.");
            }
            if (decoded == null) throw invalid("The image could not be decoded.");
            String outputFormat = expectedMime.equals("image/png") ? "png" : "jpg";
            SanitizedImage sanitized = sanitizeImage(decoded, outputFormat, maxBytes);
            bytes = sanitized.bytes();
            width = sanitized.width();
            height = sanitized.height();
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

    private static SanitizedImage sanitizeImage(BufferedImage decoded, String format, long maxBytes) throws IOException {
        int initialWidth = decoded.getWidth();
        int initialHeight = decoded.getHeight();
        double scale = Math.min(1d, (double) MAX_IMAGE_DIMENSION / Math.max(initialWidth, initialHeight));
        boolean png = "png".equals(format);
        for (int attempt = 0; attempt < 24; attempt++) {
            int width = Math.max(1, (int) Math.round(initialWidth * scale));
            int height = Math.max(1, (int) Math.round(initialHeight * scale));
            BufferedImage image = resize(decoded, width, height, png);
            float quality = png ? 0.82f : Math.max(0.62f, 0.88f - attempt * 0.06f);
            byte[] encoded = encode(image, format, quality);
            if (encoded.length <= maxBytes) return new SanitizedImage(encoded, width, height);
            if (width == 1 && height == 1) break;
            scale *= 0.8d;
        }
        throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "MEDIA_TOO_LARGE",
                "This image is still larger than the configured upload limit after safe optimization. Choose a smaller or simpler image.");
    }

    private static BufferedImage resize(BufferedImage source, int width, int height, boolean preserveAlpha) {
        int type = preserveAlpha && source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage target = new BufferedImage(width, height, type);
        Graphics2D graphics = target.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally { graphics.dispose(); }
        return target;
    }

    private static byte[] encode(BufferedImage image, String format, float quality) throws IOException {
        var writers = ImageIO.getImageWritersByFormatName(format);
        if (!writers.hasNext()) throw invalid("The image could not be safely re-encoded.");
        ImageWriter writer = writers.next();
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
                ImageOutputStream imageOutput = ImageIO.createImageOutputStream(output)) {
            if (imageOutput == null) throw new IOException("Image output stream is unavailable");
            writer.setOutput(imageOutput);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            if (parameters.canWriteCompressed()) {
                parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parameters.setCompressionQuality(quality);
            }
            writer.write(null, new javax.imageio.IIOImage(image, null, null), parameters);
            imageOutput.flush();
            return output.toByteArray();
        } finally { writer.dispose(); }
    }

    private record SanitizedImage(byte[] bytes, int width, int height) { }

    public MediaContent read(UUID id, UUID viewerId) { return read(id, viewerId, false); }

    public MediaContent read(UUID id, UUID viewerId, boolean mayPreviewSubmissions) {
        return read(id, viewerId, mayPreviewSubmissions, false);
    }

    public MediaContent read(UUID id, UUID viewerId, boolean mayPreviewSubmissions, boolean mayPreviewCultureTopics) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT storage_key,content_type,publication_state,owner_id,media_kind FROM media_assets WHERE id=?", id);
        if (rows.isEmpty()) throw notFound();
        Map<String, Object> row = rows.getFirst();
        boolean publiclyVisible = "PUBLIC".equals(row.get("publication_state"));
        UUID owner = (UUID) row.get("owner_id");
        boolean ownerCanRead = viewerId != null && viewerId.equals(owner);
        boolean moderatorCanRead = mayPreviewSubmissions
                && ("COMMUNITY_PHOTO".equals(row.get("media_kind")) || "COMMUNITY_VIDEO".equals(row.get("media_kind")) || "COMMUNITY_AUDIO".equals(row.get("media_kind")))
                && Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM community_submissions WHERE media_asset_id=? OR cover_media_asset_id=?)", Boolean.class, id, id));
        boolean cultureTopicEditorCanRead = mayPreviewCultureTopics
                && Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM culture_topics WHERE cover_media_id=?)", Boolean.class, id));
        if (!publiclyVisible && !ownerCanRead && !moderatorCanRead && !cultureTopicEditorCanRead) throw notFound();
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
    public record UploadedCommunityMedia(UUID id, String mediaType) { }
    public record MediaContent(byte[] bytes, String mimeType, boolean publicAsset) { }
}
