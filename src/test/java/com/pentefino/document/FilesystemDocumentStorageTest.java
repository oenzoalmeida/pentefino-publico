package com.pentefino.document;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class FilesystemDocumentStorageTest {
    @TempDir Path tempDir;

    @Test
    void fallsBackWhenPersistentVolumeDoesNotSupportAtomicMove() throws Exception {
        var source = Files.createTempFile(tempDir, "upload-", ".pdf");
        Files.writeString(source, "pdf-test-content");
        var storage = new FilesystemDocumentStorage(tempDir.resolve("volume").toString()) {
            @Override
            protected void moveAtomically(Path from, Path to) throws AtomicMoveNotSupportedException {
                throw new AtomicMoveNotSupportedException(from.toString(), to.toString(), "different filesystems");
            }
        };

        storage.store(source, "user/document.pdf");

        assertThat(source).doesNotExist();
        try (var stored = storage.open("user/document.pdf")) {
            assertThat(new String(stored.readAllBytes())).isEqualTo("pdf-test-content");
        }
    }

    @Test
    void warnsWhenEphemeralTempStorageIsUsedOnRender() {
        var appender = new ListAppender<ILoggingEvent>();
        appender.start();
        var logger = (Logger) LoggerFactory.getLogger(FilesystemDocumentStorage.class);
        logger.addAppender(appender);
        try {
            var tmpRoot = Path.of(System.getProperty("java.io.tmpdir")).resolve("documents-ephemeral-check");
            var persistentRoot = Path.of(System.getProperty("user.dir")).resolve("data");
            new FilesystemDocumentStorage(tmpRoot.toString(), k -> "srv-render");
            new FilesystemDocumentStorage(persistentRoot.toString(), k -> "srv-render");
            new FilesystemDocumentStorage(tmpRoot.toString(), k -> null);
        } finally {
            logger.detachAppender(appender);
        }

        assertThat(appender.list).hasSize(1);
        assertThat(appender.list.get(0).getFormattedMessage())
                .contains("efêmeros", "STORAGE_PROVIDER=r2");
    }
}
