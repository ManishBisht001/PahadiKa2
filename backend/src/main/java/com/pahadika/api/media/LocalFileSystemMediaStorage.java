package com.pahadika.api.media;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LocalFileSystemMediaStorage implements MediaStorage {
    private final Path root;
    public LocalFileSystemMediaStorage(@Value("${pahadika.media.storage.local-root}") String root) throws IOException {
        this.root = Path.of(root).toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }
    private Path resolve(String key) {
        if (!key.matches("[a-f0-9-]{36}\\.(jpg|png|mp3|m4a|ogg|wav|webm|mp4)")) throw new IllegalArgumentException("Invalid generated storage key");
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) throw new IllegalArgumentException("Storage path escaped its root");
        return path;
    }
    @Override public void store(String key, InputStream content) throws IOException {
        Path target = resolve(key);
        Path temp = Files.createTempFile(root, "upload-", ".tmp");
        try {
            Files.copy(content, temp, StandardCopyOption.REPLACE_EXISTING);
            try { Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException exception) { Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
    @Override public InputStream open(String key) throws IOException { return Files.newInputStream(resolve(key)); }
    @Override public void delete(String key) throws IOException { Files.deleteIfExists(resolve(key)); }
}
