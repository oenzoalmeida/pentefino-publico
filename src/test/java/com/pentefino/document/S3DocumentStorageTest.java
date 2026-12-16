package com.pentefino.document;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class S3DocumentStorageTest {
    @Test
    void reportsR2AsTheConfiguredBackend() {
        var storage = new S3DocumentStorage(
                "http://localhost:9000", "documents", "auto", "access", "secret");
        try {
            assertThat(storage.backendName()).isEqualTo("R2");
        } finally {
            storage.close();
        }
    }
}
