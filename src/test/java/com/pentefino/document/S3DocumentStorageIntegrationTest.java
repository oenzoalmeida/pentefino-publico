package com.pentefino.document;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Exercita put/get/delete do adapter contra um endpoint S3 compatível real
 * (servidor S3 descartável no CI), com endpoint override e path-style. Só roda quando
 * S3_TEST_ENDPOINT está definido; nunca usa o armazenamento de produção.
 */
@EnabledIfEnvironmentVariable(named = "S3_TEST_ENDPOINT", matches = ".+")
class S3DocumentStorageIntegrationTest {
    private static final String REGION = "us-east-1";

    @Test
    void storesReadsAndDeletesAgainstS3CompatibleEndpoint(@TempDir Path dir) throws Exception {
        String endpoint = System.getenv("S3_TEST_ENDPOINT");
        String access = System.getenv("S3_TEST_ACCESS_KEY");
        String secret = System.getenv("S3_TEST_SECRET_KEY");
        String bucket = "pentefino-it-" + UUID.randomUUID().toString().substring(0, 8);

        try (S3Client admin = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(REGION))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(access, secret)))
                .httpClient(UrlConnectionHttpClient.builder().build())
                .forcePathStyle(true)
                .build()) {
            try {
                admin.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
            } catch (BucketAlreadyOwnedByYouException ignored) {
                // bucket já existe
            }
        }

        S3DocumentStorage storage = new S3DocumentStorage(endpoint, bucket, REGION, access, secret);
        try {
            byte[] data = "%PDF-1.4 conteudo de teste do adapter".getBytes(StandardCharsets.UTF_8);
            Path source = dir.resolve("doc.pdf");
            Files.write(source, data);
            String key = "it/" + UUID.randomUUID() + "/doc.pdf";

            storage.store(source, key);
            assertThat(source).doesNotExist();

            try (InputStream in = storage.open(key)) {
                assertThat(in.readAllBytes()).isEqualTo(data);
            }

            storage.delete(key);
            assertThatThrownBy(() -> storage.open(key)).isInstanceOf(IOException.class);
        } finally {
            storage.close();
        }
    }
}
