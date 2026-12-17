package com.ttncrm.attachment.application;

import com.ttncrm.shared.exception.ApiException;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Component
@ConditionalOnProperty(prefix = "app.storage", name = "enabled", havingValue = "true")
public class S3ObjectStorageAdapter implements ObjectStoragePort {

    private static final Logger log = LoggerFactory.getLogger(S3ObjectStorageAdapter.class);

    private final StorageProperties props;
    private S3Client s3Client;

    public S3ObjectStorageAdapter(StorageProperties props) {
        this.props = props;
    }

    @PostConstruct
    void init() {
        this.s3Client = S3Client.builder()
                .endpointOverride(URI.create(props.getEndpoint()))
                .region(Region.of(props.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(props.getAccessKey(), props.getSecretKey())))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();

        ensureBucketExists();
    }

    private void ensureBucketExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(props.getBucket()).build());
        } catch (NoSuchBucketException ex) {
            log.info("Creating S3/MinIO bucket {}", props.getBucket());
            s3Client.createBucket(CreateBucketRequest.builder().bucket(props.getBucket()).build());
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                log.info("Creating S3/MinIO bucket {}", props.getBucket());
                s3Client.createBucket(CreateBucketRequest.builder().bucket(props.getBucket()).build());
            } else {
                log.warn("Unable to verify S3/MinIO bucket {}: {}", props.getBucket(), ex.getMessage());
            }
        }
    }

    @Override
    public void putObject(String key, InputStream data, long contentLength, String contentType) {
        ensureBucketExists();
        try {
            byte[] bytes = data.readAllBytes();
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(props.getBucket())
                            .key(key)
                            .contentType(contentType)
                            .contentLength((long) bytes.length)
                            .build(),
                    RequestBody.fromBytes(bytes)
            );
        } catch (IOException | S3Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_UPLOAD_FAILED", "Không thể lưu file lên Object Storage");
        }
    }

    @Override
    public byte[] getObject(String key) {
        try {
            ResponseBytes<GetObjectResponse> response = s3Client.getObjectAsBytes(
                    GetObjectRequest.builder().bucket(props.getBucket()).key(key).build()
            );
            return response.asByteArray();
        } catch (NoSuchKeyException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "STORAGE_OBJECT_NOT_FOUND", "Không tìm thấy nội dung file trên Storage");
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                throw new ApiException(HttpStatus.NOT_FOUND, "STORAGE_OBJECT_NOT_FOUND", "Không tìm thấy nội dung file trên Storage");
            }
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "STORAGE_DOWNLOAD_FAILED", "Không thể đọc file từ Object Storage");
        }
    }

    @Override
    public void deleteObject(String key) {
        try {
            s3Client.deleteObject(
                    DeleteObjectRequest.builder().bucket(props.getBucket()).key(key).build()
            );
        } catch (S3Exception ex) {
            log.warn("Failed to delete object {}: {}", key, ex.getMessage());
        }
    }
}
