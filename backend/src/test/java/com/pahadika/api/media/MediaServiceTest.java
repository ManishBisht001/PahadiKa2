package com.pahadika.api.media;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.pahadika.api.common.api.ApiException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

class MediaServiceTest {
    @Test
    void acceptsDecodableJpegAndStoresGeneratedKeyWithPrivateMetadata() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024 * 1024, 10_000);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "jpg", output);
        MockMultipartFile photo = new MockMultipartFile("file", "family-photo.jpg", "image/jpeg", output.toByteArray());

        UUID id = service.uploadProfileImage(UUID.randomUUID(), photo);
        assertNotNull(id);
        verify(storage).store(argThat(key -> key.matches("[a-f0-9-]{36}\\.jpg")), any());
        verify(jdbc).update(contains("INSERT INTO media_assets"), any(), any(), any(), any(), any(), any(), any(), eq("PROFILE_IMAGE"), any(), any());
    }

    @Test
    void contentPhotoUploadRemainsPrivateAndUsesSeparateAssetKind() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024 * 1024, 10_000);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "jpg", output);
        MockMultipartFile photo = new MockMultipartFile("file", "story-photo.jpg", "image/jpeg", output.toByteArray());
        service.uploadPhoto(UUID.randomUUID(), photo);
        verify(jdbc).update(contains("INSERT INTO media_assets"), any(), any(), any(), any(), any(), any(), any(), eq("CONTENT_PHOTO"), any(), any());
        verify(jdbc, never()).update(contains("UPDATE users"), any(), any());
    }

    @Test
    void rejectsMimeExtensionMismatchAndOversizedFileBeforeStorage() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 8, 10_000);
        MockMultipartFile mismatch = new MockMultipartFile("file", "portrait.png", "image/jpeg", new byte[]{1, 2, 3});
        ApiException mismatchError = assertThrows(ApiException.class, () -> service.uploadProfileImage(UUID.randomUUID(), mismatch));
        assertEquals("INVALID_MEDIA", mismatchError.code());
        MockMultipartFile oversized = new MockMultipartFile("file", "portrait.jpg", "image/jpeg", new byte[20]);
        ApiException sizeError = assertThrows(ApiException.class, () -> service.uploadProfileImage(UUID.randomUUID(), oversized));
        assertEquals(413, sizeError.status().value());
        verifyNoInteractions(storage);
    }

    @Test
    void rejectsImageMimeWithNonImageContent() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000);
        MockMultipartFile fake = new MockMultipartFile("file", "portrait.jpg", "image/jpeg", "not actually an image".getBytes());
        ApiException exception = assertThrows(ApiException.class, () -> service.uploadProfileImage(UUID.randomUUID(), fake));
        assertEquals("INVALID_MEDIA", exception.code());
        verifyNoInteractions(storage);
    }
}
