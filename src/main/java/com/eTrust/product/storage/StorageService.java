package com.eTrust.product.storage;

import java.util.Optional;

public interface StorageService {

    void store(String key, byte[] content, String contentType);

    /** Empty when the file does not exist. */
    Optional<byte[]> read(String key);

    /** Temporary signed link that downloads the file without logging in. */
    String createDownloadLink(String key);
}
