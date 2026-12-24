package com.nurulaqilahahmad.expense_reimbursement.dto.response;

import com.nurulaqilahahmad.expense_reimbursement.entity.Receipt;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReceiptResponse(UUID id, String filename, String contentType, long sizeBytes, LocalDateTime uploadedAt) {

    public static ReceiptResponse from(Receipt receipt) {
        return new ReceiptResponse(
                receipt.getId(),
                receipt.getOriginalFilename(),
                receipt.getContentType(),
                receipt.getSizeBytes(),
                receipt.getUploadedAt()
        );
    }
}
