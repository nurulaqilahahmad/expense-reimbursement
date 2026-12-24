package com.nurulaqilahahmad.expense_reimbursement.event;

import com.nurulaqilahahmad.expense_reimbursement.exception.StorageException;
import com.nurulaqilahahmad.expense_reimbursement.service.StorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Keeps stored files in step with the database, which cannot roll back changes made in S3. */
@Slf4j
@Component
public class ReceiptFileCleanupListener {

    private final StorageService storageService;

    public ReceiptFileCleanupListener(StorageService storageService) {
        this.storageService = storageService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReceiptFilesRemoved(ReceiptFilesRemovedEvent event) {
        event.objectKeys().forEach(this::deleteQuietly);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void onUploadRolledBack(ReceiptFileUploadedEvent event) {
        deleteQuietly(event.objectKey());
    }

    private void deleteQuietly(String objectKey) {
        try {
            storageService.delete(objectKey);
        } catch (StorageException ex) {
            // The database change already stands, so an orphaned file must not fail the request
            log.warn("Could not delete stored receipt {}", objectKey, ex);
        }
    }
}
