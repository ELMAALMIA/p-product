package com.eTrust.product.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.util.Optional;

@Service
public class S3StorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

    private final S3Client s3;
    private final S3Presigner presigner;
    private final StorageProperties properties;

    public S3StorageService(S3Client s3, S3Presigner presigner, StorageProperties properties) {
        this.s3 = s3;
        this.presigner = presigner;
        this.properties = properties;
    }

    @Override
    public void store(String key, byte[] content, String contentType) {
        try {
            put(key, content, contentType);
        } catch (NoSuchBucketException e) {
            // On AWS the bucket must be created on purpose, with its own access rules
            if (properties.isAws()) throw e;
            createBucket();
            put(key, content, contentType);
        }
        log.info("[STORAGE] Stored key={} size={}", key, content.length);
    }

    @Override
    public Optional<byte[]> read(String key) {
        try {
            return Optional.of(s3.getObjectAsBytes(r -> r.bucket(properties.bucket()).key(key)).asByteArray());
        } catch (NoSuchKeyException | NoSuchBucketException e) {
            return Optional.empty();
        }
    }

    @Override
    public String createDownloadLink(String key) {
        return presigner.presignGetObject(p -> p
                .signatureDuration(properties.linkValidity())
                .getObjectRequest(r -> r.bucket(properties.bucket()).key(key))
        ).url().toString();
    }

    private void put(String key, byte[] content, String contentType) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType(contentType)
                .build();
        s3.putObject(request, RequestBody.fromBytes(content));
    }

    private void createBucket() {
        try {
            s3.createBucket(CreateBucketRequest.builder().bucket(properties.bucket()).build());
            log.info("[STORAGE] Created bucket {}", properties.bucket());
        } catch (BucketAlreadyOwnedByYouException e) {
            log.debug("[STORAGE] Bucket {} was created by another request", properties.bucket());
        }
    }
}
