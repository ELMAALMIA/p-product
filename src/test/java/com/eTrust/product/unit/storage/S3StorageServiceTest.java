package com.eTrust.product.unit.storage;

import com.eTrust.product.config.StorageConfig;
import com.eTrust.product.storage.S3StorageService;
import com.eTrust.product.storage.StorageProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class S3StorageServiceTest {

    private static final byte[] CONTENT = "hello".getBytes(StandardCharsets.UTF_8);

    @Mock private S3Client s3;

    @Test
    @DisplayName("store() : should create the missing bucket on a local server, then retry")
    void store_createsMissingBucket() {
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(NoSuchBucketException.builder().build())
                .thenReturn(PutObjectResponse.builder().build());

        new S3StorageService(s3, null, properties("http://localhost:9000", "bucket"))
                .store("k", CONTENT, "text/plain");

        verify(s3).createBucket(any(CreateBucketRequest.class));
        verify(s3, times(2)).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    @DisplayName("store() : should never create a bucket on AWS")
    void store_awsMissingBucket_throws() {
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(NoSuchBucketException.builder().build());

        S3StorageService service = new S3StorageService(s3, null, properties("", "bucket"));

        assertThatThrownBy(() -> service.store("k", CONTENT, "text/plain"))
                .isInstanceOf(NoSuchBucketException.class);
        verify(s3, never()).createBucket(any(CreateBucketRequest.class));
    }

    @Test
    @DisplayName("createDownloadLink() : should use the public address, not the internal one")
    void link_usesPublicEndpoint() {
        StorageProperties properties = properties("http://internal:9000", "bucket");
        S3StorageService service = new S3StorageService(s3, new StorageConfig().s3Presigner(properties), properties);

        assertThat(service.createDownloadLink("products/1/a.pdf"))
                .startsWith("http://localhost:9000/bucket/products/1/a.pdf?")
                .contains("X-Amz-Signature=")
                .contains("X-Amz-Expires=3600");
    }

    /** Runs only against a real S3 server, for example S3_TEST_ENDPOINT=http://localhost:9000 */
    @Test
    @EnabledIfEnvironmentVariable(named = "S3_TEST_ENDPOINT", matches = "http.*")
    @DisplayName("real server : store, read and download through the signed link")
    void realServer_roundTrip() throws Exception {
        StorageProperties properties = properties(System.getenv("S3_TEST_ENDPOINT"), "test-" + UUID.randomUUID());
        StorageConfig config = new StorageConfig();
        try (S3Client client = config.s3Client(properties)) {
            S3StorageService service = new S3StorageService(client, config.s3Presigner(properties), properties);
            try {
                service.store("a/b.txt", CONTENT, "text/plain");

                assertThat(service.read("a/b.txt")).hasValueSatisfying(c -> assertThat(c).isEqualTo(CONTENT));
                assertThat(service.read("missing.txt")).isEmpty();
                String link = service.createDownloadLink("a/b.txt");
                assertThat(get(link).body()).isEqualTo(CONTENT);
                assertThat(get(link.substring(0, link.indexOf('?'))).statusCode()).isEqualTo(403);
            } finally {
                client.deleteObject(r -> r.bucket(properties.bucket()).key("a/b.txt"));
                client.deleteBucket(r -> r.bucket(properties.bucket()));
            }
        }
    }

    private static HttpResponse<byte[]> get(String url) throws Exception {
        return HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private static StorageProperties properties(String endpoint, String bucket) {
        return new StorageProperties(endpoint, "http://localhost:9000", "us-east-1", bucket,
                "product-dev", "product-dev-secret", Duration.ofHours(1));
    }
}
