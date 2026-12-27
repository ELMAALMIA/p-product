package com.eTrust.product;

import com.eTrust.product.storage.StorageService;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Replaces S3 in tests, so they never write to a real server. */
public class InMemoryStorage implements StorageService {

    public final Map<String, byte[]> files = new ConcurrentHashMap<>();

    @Override
    public void store(String key, byte[] content, String contentType) {
        files.put(key, content);
    }

    @Override
    public Optional<byte[]> read(String key) {
        return Optional.ofNullable(files.get(key));
    }

    @Override
    public String createDownloadLink(String key) {
        return "http://storage.test/" + key;
    }
}
