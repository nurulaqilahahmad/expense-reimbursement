package com.nurulaqilahahmad.expense_reimbursement.service;

import com.nurulaqilahahmad.expense_reimbursement.config.StorageProperties;
import com.nurulaqilahahmad.expense_reimbursement.exception.StorageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamSource;
import org.springframework.http.ContentDisposition;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Stores files in a private bucket on AWS S3 or any S3-compatible provider. */
@Slf4j
@Service
public class StorageService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final StorageProperties properties;

    public StorageService(S3Client s3Client, S3Presigner s3Presigner, StorageProperties properties) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.properties = properties;

        if (!StringUtils.hasText(properties.bucket())) {
            log.warn("STORAGE_BUCKET is not set, receipt uploads will fail");
        }
    }

    public void upload(String objectKey, InputStreamSource content, long size, String contentType) {
        try {
            s3Client.putObject(
                    request -> request.bucket(properties.bucket()).key(objectKey).contentType(contentType),
                    // Opens a fresh stream per attempt so the SDK can retry
                    RequestBody.fromContentProvider(() -> {
                        try {
                            return content.getInputStream();
                        } catch (IOException ex) {
                            throw new UncheckedIOException(ex);
                        }
                    }, size, contentType)
            );
        } catch (SdkException | UncheckedIOException ex) {
            throw new StorageException("Could not upload " + objectKey, ex);
        }
    }

    /** Creates a temporary link that lets a browser open the file without AWS credentials. */
    public String createViewUrl(String objectKey, String filename) {
        String disposition = ContentDisposition.inline()
                .filename(filename, StandardCharsets.UTF_8)
                .build()
                .toString();

        try {
            return s3Presigner.presignGetObject(presign -> presign
                    .signatureDuration(properties.viewUrlTtl())
                    .getObjectRequest(request -> request
                            .bucket(properties.bucket())
                            .key(objectKey)
                            .responseContentDisposition(disposition))
            ).url().toString();
        } catch (SdkException ex) {
            throw new StorageException("Could not create a link for " + objectKey, ex);
        }
    }

    public void delete(String objectKey) {
        try {
            s3Client.deleteObject(request -> request.bucket(properties.bucket()).key(objectKey));
        } catch (SdkException ex) {
            throw new StorageException("Could not delete " + objectKey, ex);
        }
    }
}
