package com.eTrust.product.storage;

public interface StorageService {

    void store(String key, byte[] content, String contentType);

    byte[] read(String key);

    /** Temporary signed link that downloads the file without logging in. */
    String createDownloadLink(String key);
}
