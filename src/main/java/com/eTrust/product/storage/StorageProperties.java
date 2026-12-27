package com.eTrust.product.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param endpoint       S3 server used by the app; blank means real AWS
 * @param publicEndpoint address put in download links, reachable by the user's browser
 * @param accessKey      blank means the default AWS credentials chain
 */
@ConfigurationProperties("app.storage")
public record StorageProperties(
        String endpoint,
        String publicEndpoint,
        String region,
        String bucket,
        String accessKey,
        String secretKey,
        Duration linkValidity
) {
    public boolean isAws() {
        return endpoint == null || endpoint.isBlank();
    }
}
