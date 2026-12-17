package com.ttncrm.attachment.application;

import com.ttncrm.shared.exception.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.storage", name = "enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryObjectStorageAdapter implements ObjectStoragePort {

    private final Map<String, byte[]> store = new ConcurrentHashMap<>();

    @Override
    public void putObject(String key, InputStream data, long contentLength, String contentType) {
        try {
            store.put(key, data.readAllBytes());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_UPLOAD_FAILED", "Không thể đọc dữ liệu file");
        }
    }

    @Override
    public byte[] getObject(String key) {
        byte[] bytes = store.get(key);
        if (bytes == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "STORAGE_OBJECT_NOT_FOUND", "Không tìm thấy nội dung file");
        }
        return bytes;
    }

    @Override
    public void deleteObject(String key) {
        store.remove(key);
    }
}
