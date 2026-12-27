package com.nurulaqilahahmad.expense_reimbursement.service;

import com.nurulaqilahahmad.expense_reimbursement.dto.response.ReceiptResponse;
import com.nurulaqilahahmad.expense_reimbursement.dto.response.ReceiptUrlResponse;
import com.nurulaqilahahmad.expense_reimbursement.entity.EnumExpenseClaimStatus;
import com.nurulaqilahahmad.expense_reimbursement.entity.EnumReceiptFileType;
import com.nurulaqilahahmad.expense_reimbursement.entity.ExpenseClaim;
import com.nurulaqilahahmad.expense_reimbursement.entity.ExpenseItem;
import com.nurulaqilahahmad.expense_reimbursement.entity.Receipt;
import com.nurulaqilahahmad.expense_reimbursement.event.ReceiptFileUploadedEvent;
import com.nurulaqilahahmad.expense_reimbursement.event.ReceiptFilesRemovedEvent;
import com.nurulaqilahahmad.expense_reimbursement.exception.ExpenseClaimNotFoundException;
import com.nurulaqilahahmad.expense_reimbursement.exception.InvalidExpenseClaimStateException;
import com.nurulaqilahahmad.expense_reimbursement.exception.InvalidRequestException;
import com.nurulaqilahahmad.expense_reimbursement.exception.ReceiptNotFoundException;
import com.nurulaqilahahmad.expense_reimbursement.repository.ExpenseItemRepository;
import com.nurulaqilahahmad.expense_reimbursement.repository.ReceiptRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@Service
public class ReceiptService {

    private static final int MAX_FILENAME_LENGTH = 255;

    private final ReceiptRepository receiptRepository;
    private final ExpenseItemRepository expenseItemRepository;
    private final StorageService storageService;
    private final ApplicationEventPublisher eventPublisher;

    public ReceiptService(
            ReceiptRepository receiptRepository,
            ExpenseItemRepository expenseItemRepository,
            StorageService storageService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.receiptRepository = receiptRepository;
        this.expenseItemRepository = expenseItemRepository;
        this.storageService = storageService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ReceiptResponse uploadReceipt(UUID claimId, UUID itemId, MultipartFile file, String identityProviderId) {
        ExpenseItem item = expenseItemRepository.findByIdAndClaim_Id(itemId, claimId)
                .filter(found -> isOwner(found.getClaim(), identityProviderId))
                .orElseThrow(() -> new ExpenseClaimNotFoundException(claimId));

        requireDraft(item.getClaim());

        EnumReceiptFileType fileType = detectFileType(file);
        String objectKey = "receipts/%s/%s.%s".formatted(claimId, UUID.randomUUID(), fileType.getExtension());

        // Published before the upload so that the file is also cleaned up if the upload itself fails halfway
        eventPublisher.publishEvent(new ReceiptFileUploadedEvent(objectKey));
        storageService.upload(objectKey, file, file.getSize(), fileType.getContentType());

        Receipt receipt = new Receipt();
        receipt.setItem(item);
        receipt.setObjectKey(objectKey);
        receipt.setOriginalFilename(cleanFilename(file.getOriginalFilename(), fileType));
        receipt.setContentType(fileType.getContentType());
        receipt.setSizeBytes(file.getSize());

        return ReceiptResponse.from(receiptRepository.save(receipt));
    }

    /** @param reviewer whether the user is a manager or finance, who may open receipts of any submitted claim */
    @Transactional(readOnly = true)
    public ReceiptUrlResponse getReceiptUrl(UUID receiptId, String identityProviderId, boolean reviewer) {
        Receipt receipt = receiptRepository.findById(receiptId)
                .filter(found -> {
                    ExpenseClaim claim = found.getItem().getClaim();
                    return isOwner(claim, identityProviderId)
                            || (reviewer && claim.getStatus() != EnumExpenseClaimStatus.DRAFT);
                })
                .orElseThrow(() -> new ReceiptNotFoundException(receiptId));

        return new ReceiptUrlResponse(
                storageService.createViewUrl(receipt.getObjectKey(), receipt.getOriginalFilename())
        );
    }

    @Transactional
    public void deleteReceipt(UUID receiptId, String identityProviderId) {
        Receipt receipt = receiptRepository.findById(receiptId)
                .filter(found -> isOwner(found.getItem().getClaim(), identityProviderId))
                .orElseThrow(() -> new ReceiptNotFoundException(receiptId));

        requireDraft(receipt.getItem().getClaim());

        receipt.getItem().getReceipts().remove(receipt);    // deleted as an orphan by Hibernate
        eventPublisher.publishEvent(new ReceiptFilesRemovedEvent(List.of(receipt.getObjectKey())));
    }

    private static boolean isOwner(ExpenseClaim claim, String identityProviderId) {
        return claim.getEmployee() != null
                && claim.getEmployee().getIdentityProviderId().equals(identityProviderId);
    }

    private static void requireDraft(ExpenseClaim claim) {
        if (claim.getStatus() != EnumExpenseClaimStatus.DRAFT) {
            throw new InvalidExpenseClaimStateException("Receipts can only be changed on DRAFT claims");
        }
    }

    private static EnumReceiptFileType detectFileType(MultipartFile file) {
        try (InputStream content = file.getInputStream()) {
            return EnumReceiptFileType.detect(content.readNBytes(EnumReceiptFileType.SIGNATURE_LENGTH))
                    .orElseThrow(() -> new InvalidRequestException("Receipts must be JPG, PNG or PDF files"));
        } catch (IOException ex) {
            throw new InvalidRequestException("The uploaded file could not be read");
        }
    }

    private static String cleanFilename(String filename, EnumReceiptFileType fileType) {
        String name = filename == null ? "" : StringUtils.getFilename(filename.replace('\\', '/'))
                .replaceAll("\\p{Cntrl}", "")
                .trim();

        if (name.isEmpty()) {
            return "receipt." + fileType.getExtension();
        }

        // Keep the end of an overlong name, which holds the extension
        return name.substring(Math.max(0, name.length() - MAX_FILENAME_LENGTH));
    }
}
