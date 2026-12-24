package com.nurulaqilahahmad.expense_reimbursement.event;

/** A file is being stored for a receipt, and must be cleaned up if the transaction rolls back. */
public record ReceiptFileUploadedEvent(String objectKey) {
}
