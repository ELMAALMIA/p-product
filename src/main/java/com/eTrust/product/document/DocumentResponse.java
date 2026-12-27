package com.eTrust.product.document;

import java.time.Instant;

public record DocumentResponse(
        Long id,
        Long productId,
        DocumentType type,
        String sha256,
        long sizeBytes,
        String createdBy,
        Instant createdAt,
        String downloadUrl
) {}
