package com.eTrust.product.document;

/**
 * @param intact       true when the stored file still has the hash recorded at creation
 * @param actualSha256 null when the file is missing from the storage
 */
public record DocumentVerification(
        Long documentId,
        boolean intact,
        String expectedSha256,
        String actualSha256
) {}
