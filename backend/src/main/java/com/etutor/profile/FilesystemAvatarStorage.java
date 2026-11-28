package com.etutor.profile;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.Optional;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.avatar.provider", havingValue = "filesystem")
class FilesystemAvatarStorage implements AvatarStorage {
    private final Path root;

    FilesystemAvatarStorage(@Value("${app.avatar.directory}") String directory) throws IOException {
        root = Files.createDirectories(Path.of(directory).toAbsolutePath().normalize());
    }

    public void store(UUID owner, byte[] png) {
        try {
            Path temporary = Files.createTempFile(root, "avatar-", ".tmp");
            try {
                Files.write(temporary, png);
                Files.move(temporary, root.resolve(owner + ".png"),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not store avatar", ex);
        }
    }

    public Optional<byte[]> read(UUID owner) {
        try {
            return Optional.of(Files.readAllBytes(root.resolve(owner + ".png")));
        } catch (NoSuchFileException ex) {
            return Optional.empty();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read avatar", ex);
        }
    }
}
