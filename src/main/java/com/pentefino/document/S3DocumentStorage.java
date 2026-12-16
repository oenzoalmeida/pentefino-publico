package com.pentefino.document;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "r2")
public class S3DocumentStorage implements DocumentStorage {
    private final String bucket;
    private final S3Client client;

    public S3DocumentStorage(
            @Value("${app.storage.s3.endpoint}") String endpoint,
            @Value("${app.storage.s3.bucket}") String bucket,
            @Value("${app.storage.s3.region:auto}") String region,
            @Value("${app.storage.s3.access-key}") String accessKey,
            @Value("${app.storage.s3.secret-key}") String secretKey) {
        require("S3_ENDPOINT", endpoint);
        require("S3_BUCKET", bucket);
        require("S3_ACCESS_KEY", accessKey);
        require("S3_SECRET_KEY", secretKey);
        this.bucket = bucket;
        this.client = S3Client.builder()
                .httpClient(UrlConnectionHttpClient.builder().build())
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .forcePathStyle(true)
                .build();
    }

    @Override
    public void store(Path source, String key) throws IOException {
        try {
            client.putObject(PutObjectRequest.builder().bucket(bucket).key(key).build(), RequestBody.fromFile(source));
            Files.delete(source);
        } catch (RuntimeException e) {
            throw new IOException("Falha ao enviar documento para armazenamento S3", e);
        }
    }

    @Override
    public InputStream open(String key) throws IOException {
        try {
            ResponseInputStream<GetObjectResponse> stream = client.getObject(
                    GetObjectRequest.builder().bucket(bucket).key(key).build());
            return stream;
        } catch (RuntimeException e) {
            throw new IOException("Falha ao ler documento do armazenamento S3", e);
        }
    }

    @Override
    public void delete(String key) throws IOException {
        try {
            client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        } catch (RuntimeException e) {
            throw new IOException("Falha ao remover documento do armazenamento S3", e);
        }
    }

    @Override
    public String backendName() {
        return "R2";
    }

    @PreDestroy
    void close() {
        client.close();
    }

    private static void require(String name, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " é obrigatório quando STORAGE_PROVIDER=r2");
        }
    }
}
