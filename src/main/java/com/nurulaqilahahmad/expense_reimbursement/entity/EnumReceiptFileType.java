package com.nurulaqilahahmad.expense_reimbursement.entity;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/** Accepted receipt files, recognised by their leading bytes because the name and type sent by a client can be faked. */
public enum EnumReceiptFileType {

    JPEG("image/jpeg", "jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    PNG("image/png", "png", new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}),
    PDF("application/pdf", "pdf", "%PDF-".getBytes(StandardCharsets.US_ASCII));

    public static final int SIGNATURE_LENGTH = 8;

    private final String contentType;
    private final String extension;
    private final byte[] signature;

    EnumReceiptFileType(String contentType, String extension, byte[] signature) {
        this.contentType = contentType;
        this.extension = extension;
        this.signature = signature;
    }

    public static Optional<EnumReceiptFileType> detect(byte[] header) {
        return Arrays.stream(values())
                .filter(type -> header.length >= type.signature.length
                        && Arrays.equals(header, 0, type.signature.length, type.signature, 0, type.signature.length))
                .findFirst();
    }

    public String getContentType() {
        return contentType;
    }

    public String getExtension() {
        return extension;
    }
}
