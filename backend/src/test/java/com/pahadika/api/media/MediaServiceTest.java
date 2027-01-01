package com.pahadika.api.media;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.pahadika.api.common.api.ApiException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

class MediaServiceTest {
    @Test
    void acceptsDecodableJpegAndStoresGeneratedKeyWithPrivateMetadata() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024 * 1024, 10_000, 1024 * 1024, 50 * 1024 * 1024);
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
        MediaService service = new MediaService(jdbc, storage, 1024 * 1024, 10_000, 1024 * 1024, 50 * 1024 * 1024);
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
        MediaService service = new MediaService(jdbc, storage, 8, 10_000, 16, 50 * 1024 * 1024);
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
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        MockMultipartFile fake = new MockMultipartFile("file", "portrait.jpg", "image/jpeg", "not actually an image".getBytes());
        ApiException exception = assertThrows(ApiException.class, () -> service.uploadProfileImage(UUID.randomUUID(), fake));
        assertEquals("INVALID_MEDIA", exception.code());
        verifyNoInteractions(storage);
    }

    @Test
    void acceptsLessonAudioUsingSharedMediaStorageAndPrivateMetadata() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        MockMultipartFile audio = new MockMultipartFile("file", "lesson.ogg", "audio/ogg", new byte[]{'O', 'g', 'g', 'S', 1, 2, 3});

        UUID id = service.uploadLessonAudio(UUID.randomUUID(), audio);
        assertNotNull(id);
        verify(storage).store(argThat(key -> key.matches("[a-f0-9-]{36}\\.ogg")), any());
        verify(jdbc).update(contains("'LESSON_AUDIO','PRIVATE',NULL,NULL"), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void rejectsAudioContentThatDoesNotMatchItsExtension() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        MockMultipartFile fake = new MockMultipartFile("file", "lesson.ogg", "audio/ogg", "not audio".getBytes());

        ApiException error = assertThrows(ApiException.class, () -> service.uploadLessonAudio(UUID.randomUUID(), fake));
        assertEquals("INVALID_MEDIA", error.code());
        verifyNoInteractions(storage, jdbc);
    }

    @Test
    void acceptsLessonAudioFormatsAndHarmlessBrowserMimeParameters() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        Map<String, Object[]> formats = Map.of(
                "voice.mp3", new Object[]{"audio/mpeg", new byte[]{'I', 'D', '3', 1}},
                "voice-alias.mp3", new Object[]{"audio/x-mp3", new byte[]{'I', 'D', '3', 1}},
                "voice.m4a", new Object[]{"audio/mp4; codecs=mp4a.40.2", new byte[]{0, 0, 0, 16, 'f', 't', 'y', 'p', 'M', '4', 'A', ' ' }},
                "voice-alias.m4a", new Object[]{"audio/x-m4a", new byte[]{0, 0, 0, 16, 'f', 't', 'y', 'p', 'M', '4', 'A', ' ' }},
                "voice.ogg", new Object[]{"application/ogg; charset=binary", new byte[]{'O', 'g', 'g', 'S', 1}},
                "voice-alias.ogg", new Object[]{"audio/x-ogg", new byte[]{'O', 'g', 'g', 'S', 1}},
                "voice.wav", new Object[]{"audio/x-wav; rate=44100", new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E'}},
                "voice-alias.wav", new Object[]{"audio/vnd.wave", new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E'}},
                "voice.webm", new Object[]{"audio/webm;codecs=opus", new byte[]{0x1a, 0x45, (byte) 0xdf, (byte) 0xa3, 1}});

        for (Map.Entry<String, Object[]> format : formats.entrySet()) {
            UUID id = service.uploadLessonAudio(UUID.randomUUID(), new MockMultipartFile("file", format.getKey(), (String) format.getValue()[0], (byte[]) format.getValue()[1]));
            assertNotNull(id, format.getKey());
        }

        verify(storage, times(9)).store(anyString(), any(InputStream.class));
        verify(jdbc, times(9)).update(contains("'LESSON_AUDIO','PRIVATE',NULL,NULL"), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void lessonAudioRejectsMismatchedMimeEvenWhenFilenameLooksSupported() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        MockMultipartFile mismatch = new MockMultipartFile("file", "voice.mp3", "audio/webm;codecs=opus", new byte[]{'I', 'D', '3', 1});

        ApiException error = assertThrows(ApiException.class, () -> service.uploadLessonAudio(UUID.randomUUID(), mismatch));

        assertEquals("INVALID_MEDIA", error.code());
        verifyNoInteractions(storage, jdbc);
    }

    @Test
    void acceptsAdminVideoWithMimeParametersAndStoresCanonicalMetadata() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        byte[] mp4 = new byte[]{0, 0, 0, 16, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm', 0, 0, 0, 0};

        UUID mediaId = service.uploadLocationVideo(UUID.randomUUID(), new MockMultipartFile("file", "clip.mp4", "video/mp4; codecs=avc1", mp4));

        assertNotNull(mediaId);
        verify(storage).store(argThat(key -> key.matches("[a-f0-9-]{36}\\.mp4")), any(InputStream.class));
        verify(jdbc).update(contains("'PRIVATE',NULL,NULL"), any(), any(), any(), any(), any(), any(), any(), eq("LOCATION_VIDEO"));
    }

    @Test
    void acceptsRecorderWebmAudioWithCodecMimeParametersAndKeepsSignatureCheck() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        byte[] webm = new byte[]{0x1a, 0x45, (byte) 0xdf, (byte) 0xa3, 0x01, 0x02};
        MockMultipartFile audio = new MockMultipartFile("file", "recording.webm", "audio/webm;codecs=opus", webm);

        UUID id = service.uploadCommunityStoryAudio(UUID.randomUUID(), audio);

        assertNotNull(id);
        verify(storage).store(argThat(key -> key.matches("[a-f0-9-]{36}\\.webm")), any());
        verify(jdbc).update(contains("'COMMUNITY_AUDIO','PRIVATE',NULL,NULL"), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void acceptsAllCommunityStoryAudioFormatsAndBrowserMimeAliases() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        Map<String, Object[]> formats = Map.of(
                "story.mp3", new Object[]{"audio/mpeg", new byte[]{'I', 'D', '3', 1}},
                "story-alias.mp3", new Object[]{"audio/x-mp3", new byte[]{'I', 'D', '3', 1}},
                "story.m4a", new Object[]{"audio/mp4; codecs=mp4a.40.2", new byte[]{0, 0, 0, 16, 'f', 't', 'y', 'p', 'M', '4', 'A', ' '}},
                "story-alias.m4a", new Object[]{"audio/x-m4a", new byte[]{0, 0, 0, 16, 'f', 't', 'y', 'p', 'M', '4', 'A', ' '}},
                "story.ogg", new Object[]{"audio/ogg", new byte[]{'O', 'g', 'g', 'S', 1}},
                "story-alias.ogg", new Object[]{"application/ogg; charset=binary", new byte[]{'O', 'g', 'g', 'S', 1}},
                "story.wav", new Object[]{"audio/wav", new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E'}},
                "story-alias.wav", new Object[]{"audio/vnd.wave", new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E'}},
                "story.webm", new Object[]{"audio/webm;codecs=opus", new byte[]{0x1a, 0x45, (byte) 0xdf, (byte) 0xa3, 1}});

        for (Map.Entry<String, Object[]> format : formats.entrySet()) {
            UUID id = service.uploadCommunityStoryAudio(UUID.randomUUID(), new MockMultipartFile(
                    "file", format.getKey(), (String) format.getValue()[0], (byte[]) format.getValue()[1]));
            assertNotNull(id, format.getKey());
        }

        verify(storage, times(9)).store(anyString(), any(InputStream.class));
        verify(jdbc, times(9)).update(contains("'COMMUNITY_AUDIO','PRIVATE',NULL,NULL"), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void recorderWebmStillRejectsWrongContainerSignature() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        MockMultipartFile audio = new MockMultipartFile("file", "recording.webm", "audio/webm;codecs=opus", "not webm".getBytes());

        ApiException error = assertThrows(ApiException.class, () -> service.uploadCommunityStoryAudio(UUID.randomUUID(), audio));

        assertEquals("INVALID_MEDIA", error.code());
        verifyNoInteractions(storage, jdbc);
    }

    @Test
    void acceptsPrivateCommunityVideoOnlyWhenContainerSignatureMatches() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        byte[] mp4 = new byte[]{0, 0, 0, 16, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm', 0, 0, 0, 0};
        MockMultipartFile video = new MockMultipartFile("file", "hills.mp4", "video/mp4", mp4);

        MediaService.UploadedCommunityMedia uploaded = service.uploadCommunityMedia(UUID.randomUUID(), video);

        assertEquals("VIDEO", uploaded.mediaType());
        verify(storage).store(argThat(key -> key.matches("[a-f0-9-]{36}\\.mp4")), any());
        verify(jdbc).update(contains("VALUES (?,?,?,?,?,?,?,?,'PRIVATE',NULL,NULL)"), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void rejectsCommunityVideoWhenMimeOrMagicDoesNotMatch() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        MockMultipartFile fake = new MockMultipartFile("file", "executable.mp4", "video/mp4", "not a video file".getBytes());

        ApiException error = assertThrows(ApiException.class, () -> service.uploadCommunityMedia(UUID.randomUUID(), fake));

        assertEquals("INVALID_MEDIA", error.code());
        verifyNoInteractions(storage, jdbc);
    }

    @Test
    void communityPhotoUsesTheExistingImageDecoderAndPrivateStorage() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024 * 1024, 10_000, 1024, 50 * 1024 * 1024);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", output);
        MockMultipartFile photo = new MockMultipartFile("file", "community.png", "image/png", output.toByteArray());

        MediaService.UploadedCommunityMedia uploaded = service.uploadCommunityMedia(UUID.randomUUID(), photo);

        assertEquals("PHOTO", uploaded.mediaType());
        verify(jdbc).update(contains("INSERT INTO media_assets"), any(), any(), any(), any(), any(), any(), any(),
                eq("COMMUNITY_PHOTO"), any(), any());
    }

    @Test
    void acceptsCameraSizedJpegAndStoresBoundedSanitizedImage() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 5 * 1024 * 1024, 40_000_000, 1024, 50 * 1024 * 1024);
        BufferedImage camera = new BufferedImage(4032, 3024, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < camera.getHeight(); y++) {
            for (int x = 0; x < camera.getWidth(); x++) {
                int red = (x * 255) / camera.getWidth();
                int green = (y * 255) / camera.getHeight();
                camera.setRGB(x, y, (red << 16) | (green << 8) | ((red + green) / 2));
            }
        }
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        ImageIO.write(camera, "jpg", input);
        assertTrue(input.size() < 5 * 1024 * 1024, "fixture must exercise an ordinary accepted camera photo");
        MockMultipartFile photo = new MockMultipartFile("file", "camera.jpg", "image/jpeg", input.toByteArray());
        AtomicReference<byte[]> stored = new AtomicReference<>();
        doAnswer(call -> { stored.set(((InputStream) call.getArgument(1)).readAllBytes()); return null; })
                .when(storage).store(anyString(), any(InputStream.class));

        service.uploadCommunityMedia(UUID.randomUUID(), photo);

        assertNotNull(stored.get());
        assertTrue(stored.get().length <= 5 * 1024 * 1024);
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(stored.get()));
        assertNotNull(decoded);
        assertTrue(decoded.getWidth() <= 2560);
        assertTrue(decoded.getHeight() <= 2560);
    }

    @Test
    void preservesPngTransparencyAfterSanitization() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024 * 1024, 10_000, 1024, 50 * 1024 * 1024);
        BufferedImage transparent = new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB);
        transparent.setRGB(4, 4, 0x5a336699);
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        ImageIO.write(transparent, "png", input);
        MockMultipartFile photo = new MockMultipartFile("file", "transparent.png", "image/png", input.toByteArray());
        AtomicReference<byte[]> stored = new AtomicReference<>();
        doAnswer(call -> { stored.set(((InputStream) call.getArgument(1)).readAllBytes()); return null; })
                .when(storage).store(anyString(), any(InputStream.class));

        service.uploadCommunityMedia(UUID.randomUUID(), photo);

        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(stored.get()));
        assertNotNull(decoded);
        assertEquals(0x5a, (decoded.getRGB(4, 4) >>> 24) & 0xff);
    }

    @Test
    void rejectsImageOverPixelLimitBeforeStorage() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024 * 1024, 10_000, 1024, 50 * 1024 * 1024);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(101, 100, BufferedImage.TYPE_INT_RGB), "png", output);
        MockMultipartFile photo = new MockMultipartFile("file", "too-many-pixels.png", "image/png", output.toByteArray());

        ApiException error = assertThrows(ApiException.class, () -> service.uploadCommunityMedia(UUID.randomUUID(), photo));

        assertEquals("INVALID_MEDIA", error.code());
        assertTrue(error.getMessage().contains("pixel limit"));
        verifyNoInteractions(storage);
    }

    @Test
    void privateCommunityMediaIsNotReadableByAnonymousVisitors() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        UUID id = UUID.randomUUID();
        Map<String, Object> row = new HashMap<>();
        row.put("storage_key", "private.mp4"); row.put("content_type", "video/mp4"); row.put("publication_state", "PRIVATE");
        row.put("owner_id", UUID.randomUUID()); row.put("media_kind", "COMMUNITY_VIDEO");
        when(jdbc.queryForList(contains("SELECT storage_key"), eq(id))).thenReturn(List.of(row));

        ApiException anonymousError = assertThrows(ApiException.class, () -> service.read(id, null, false));
        ApiException otherUserError = assertThrows(ApiException.class, () -> service.read(id, UUID.randomUUID(), false));

        assertEquals(HttpStatus.NOT_FOUND, anonymousError.status());
        assertEquals(HttpStatus.NOT_FOUND, otherUserError.status());
        verifyNoInteractions(storage);
    }

    @Test
    void moderatorCanPreviewOnlyCommunityMediaLinkedToASubmission() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        UUID id = UUID.randomUUID();
        Map<String, Object> row = new HashMap<>();
        row.put("storage_key", UUID.randomUUID() + ".mp4"); row.put("content_type", "video/mp4"); row.put("publication_state", "PRIVATE");
        row.put("owner_id", UUID.randomUUID()); row.put("media_kind", "COMMUNITY_VIDEO");
        when(jdbc.queryForList(contains("SELECT storage_key"), eq(id))).thenReturn(List.of(row));
        when(jdbc.queryForObject(contains("SELECT EXISTS(SELECT 1 FROM community_submissions"), eq(Boolean.class), eq(id), eq(id))).thenReturn(true);
        when(storage.open(anyString())).thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3}));

        MediaService.MediaContent content = service.read(id, UUID.randomUUID(), true);

        assertEquals("video/mp4", content.mimeType());
        assertFalse(content.publicAsset());
        verify(storage).open(row.get("storage_key").toString());
    }

    @Test
    void cultureEditorCanPreviewPrivateImageAttachedToCultureTopic() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class); MediaStorage storage = mock(MediaStorage.class);
        MediaService service = new MediaService(jdbc, storage, 1024, 10_000, 1024, 50 * 1024 * 1024);
        UUID id = UUID.randomUUID();
        Map<String, Object> row = new HashMap<>();
        row.put("storage_key", "topic-cover.jpg"); row.put("content_type", "image/jpeg"); row.put("publication_state", "PRIVATE");
        row.put("owner_id", UUID.randomUUID()); row.put("media_kind", "CONTENT_PHOTO");
        when(jdbc.queryForList(contains("SELECT storage_key"), eq(id))).thenReturn(List.of(row));
        when(jdbc.queryForObject(contains("FROM culture_topics WHERE cover_media_id=?"), eq(Boolean.class), eq(id))).thenReturn(true);
        when(storage.open("topic-cover.jpg")).thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3}));

        MediaService.MediaContent content = service.read(id, UUID.randomUUID(), false, true);

        assertEquals("image/jpeg", content.mimeType());
        assertFalse(content.publicAsset());
        verify(storage).open("topic-cover.jpg");
    }
}
