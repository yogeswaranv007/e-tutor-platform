package com.etutor.profile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FilesystemAvatarStorageTest {
    @TempDir Path directory;

    @Test
    void replacesAnOwnersPhotoWithoutChangingOtherOwnersPhotos() throws Exception {
        var storage = new FilesystemAvatarStorage(directory.toString());
        var owner = UUID.randomUUID();
        var other = UUID.randomUUID();
        assertThat(storage.read(owner)).isEmpty();
        storage.store(owner, new byte[]{1});
        storage.store(other, new byte[]{2});
        storage.store(owner, new byte[]{3, 4});
        var reopened = new FilesystemAvatarStorage(directory.toString());
        assertThat(reopened.read(owner).orElseThrow()).containsExactly(3, 4);
        assertThat(reopened.read(other).orElseThrow()).containsExactly(2);
    }
}
