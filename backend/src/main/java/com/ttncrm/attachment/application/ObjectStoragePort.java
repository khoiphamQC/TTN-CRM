package com.ttncrm.attachment.application;

import java.io.InputStream;

public interface ObjectStoragePort {

    void putObject(String key, InputStream data, long contentLength, String contentType);

    byte[] getObject(String key);

    void deleteObject(String key);
}
