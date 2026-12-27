package com.nurulaqilahahmad.expense_reimbursement.service;

import com.nurulaqilahahmad.expense_reimbursement.dto.request.CreateExpenseClaimRequest;
import com.nurulaqilahahmad.expense_reimbursement.dto.request.ExpenseItemRequest;
import com.nurulaqilahahmad.expense_reimbursement.dto.request.RejectExpenseClaimRequest;
import com.nurulaqilahahmad.expense_reimbursement.dto.request.UpdateExpenseClaimRequest;
import com.nurulaqilahahmad.expense_reimbursement.dto.response.ExpenseClaimResponse;
import com.nurulaqilahahmad.expense_reimbursement.entity.AppUser;
import com.nurulaqilahahmad.expense_reimbursement.entity.EnumExpenseClaimStatus;
import com.nurulaqilahahmad.expense_reimbursement.entity.ExpenseItem;
import com.nurulaqilahahmad.expense_reimbursement.entity.Receipt;
import com.nurulaqilahahmad.expense_reimbursement.event.ReceiptFilesRemovedEvent;
import com.nurulaqilahahmad.expense_reimbursement.exception.ExpenseClaimNotFoundException;
import com.nurulaqilahahmad.expense_reimbursement.entity.ExpenseClaim;
import com.nurulaqilahahmad.expense_reimbursement.exception.InvalidExpenseClaimStateException;
import com.nurulaqilahahmad.expense_reimbursement.exception.InvalidRequestException;
import com.nurulaqilahahmad.expense_reimbursement.mapper.ExpenseClaimMapper;
import com.nurulaqilahahmad.expense_reimbursement.repository.ExpenseClaimRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ExpenseClaimService {

    private final ExpenseClaimRepository expenseClaimRepository;
    private final AppUserService appUserService;
    private final ApplicationEventPublisher eventPublisher;

    public ExpenseClaimService(
            ExpenseClaimRepository expenseClaimRepository,
            AppUserService appUserService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.expenseClaimRepository = expenseClaimRepository;
        this.appUserService = appUserService;
        this.eventPublisher = eventPublisher;
    }

    // ===============================================================================================================
    // EMPLOYEE services
    // ===============================================================================================================

    public ExpenseClaimResponse createClaim(CreateExpenseClaimRequest request, String identityProviderId) {
        AppUser employee = appUserService.getByIdentityProviderId(identityProviderId);

        ExpenseClaim claim = ExpenseClaimMapper.toEntity(request);

        BigDecimal totalAmount = claim.getItems()
                .stream()
                .map(ExpenseItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        claim.setEmployee(employee);
        claim.setTotalAmount(totalAmount);

        ExpenseClaim savedClaim = expenseClaimRepository.save(claim);

        return ExpenseClaimMapper.toResponse(savedClaim);
    }

    @Transactional
    public ExpenseClaimResponse updateClaim(UUID id, UpdateExpenseClaimRequest request, String identityProviderId) {
        ExpenseClaim existingClaim = findClaimByEmployee_Id(id, identityProviderId);

        if (existingClaim.getStatus() != EnumExpenseClaimStatus.DRAFT) {
            throw new InvalidExpenseClaimStateException("Only DRAFT claims can be edited");
        }

        existingClaim.setTitle(request.getTitle());
        existingClaim.setDescription(request.getDescription());

        // Items are matched by ID so that an edited item keeps its receipts
        Map<UUID, ExpenseItem> remainingItems = new HashMap<>();
        existingClaim.getItems().forEach(item -> remainingItems.put(item.getId(), item));

        List<ExpenseItem> newItems = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (ExpenseItemRequest itemRequest : request.getItems()) {
            ExpenseItem item;

            if (itemRequest.getId() == null) {
                item = new ExpenseItem();
                item.setClaim(existingClaim);
                newItems.add(item);
            } else {
                item = remainingItems.remove(itemRequest.getId());
                if (item == null) {
                    throw new InvalidRequestException("Expense item is duplicated or does not belong to this claim: " + itemRequest.getId());
                }
            }

            item.setDescription(itemRequest.getDescription());
            item.setAmount(itemRequest.getAmount());
            item.setExpenseDate(itemRequest.getExpenseDate());
            item.setCategory(itemRequest.getCategory());
            totalAmount = totalAmount.add(item.getAmount());
        }

        // Items missing from the request were removed by the employee; Hibernate deletes them as orphans
        publishReceiptFilesRemoved(remainingItems.values());
        existingClaim.getItems().removeAll(remainingItems.values());
        existingClaim.getItems().addAll(newItems);
        existingClaim.setTotalAmount(totalAmount);

        ExpenseClaim savedExistingClaim = expenseClaimRepository.saveAndFlush(existingClaim);

        return ExpenseClaimMapper.toResponse(savedExistingClaim);
    }

    public ExpenseClaimResponse submitClaim(UUID id, String identityProviderId) {

        ExpenseClaim claim = findClaimByEmployee_Id(id, identityProviderId);

        if (claim.getStatus() != EnumExpenseClaimStatus.DRAFT) {
            throw new InvalidExpenseClaimStateException("Only DRAFT claims can be submitted");
        }

        if (claim.getItems() == null || claim.getItems().isEmpty()) {
            throw new InvalidExpenseClaimStateException("A claim must contain at least one expense item before submission");
        }

        claim.setStatus(EnumExpenseClaimStatus.SUBMITTED);
        claim.setSubmissionDate(LocalDateTime.now());

        ExpenseClaim savedClaim = expenseClaimRepository.save(claim);

        return ExpenseClaimMapper.toResponse(savedClaim);
    }

    public ExpenseClaimResponse reviseClaim(UUID id, String identityProviderId) {

        ExpenseClaim claim = findClaimByEmployee_Id(id, identityProviderId);

        if (claim.getStatus() != EnumExpenseClaimStatus.REJECTED) {
            throw new InvalidExpenseClaimStateException("Only REJECTED claims can be revised");
        }

        claim.setStatus(EnumExpenseClaimStatus.DRAFT);
        claim.setRejectionReason(null);
        claim.setRejectedAt(null);

        ExpenseClaim savedClaim = expenseClaimRepository.save(claim);

        return ExpenseClaimMapper.toResponse(savedClaim);
    }

    @Transactional
    public void deleteClaim(UUID id, String identityProviderId) {
        ExpenseClaim claim = findClaimByEmployee_Id(id, identityProviderId);
        // not expenseClaimRepository.deleteById(id); bcs to control what happens if the claim doesn't exist or draft
        if (claim.getStatus() != EnumExpenseClaimStatus.DRAFT) {
            throw new InvalidExpenseClaimStateException("Only DRAFT claims can be deleted");
        }

        publishReceiptFilesRemoved(claim.getItems());
        expenseClaimRepository.delete(claim);
    }

    // ===============================================================================================================
    // MANAGER services
    // ===============================================================================================================

    public List<ExpenseClaimResponse> getPendingClaims() {
        return expenseClaimRepository.findByStatus(EnumExpenseClaimStatus.SUBMITTED)
                .stream()
                .map(ExpenseClaimMapper::toResponse)
                .toList();
    }

    public ExpenseClaimResponse getPendingClaimById(UUID id) {

        ExpenseClaim claim = expenseClaimRepository.findById(id).orElseThrow(() ->new ExpenseClaimNotFoundException(id));

        if (claim.getStatus() != EnumExpenseClaimStatus.SUBMITTED) {
            throw new InvalidExpenseClaimStateException("Claim is not pending review");
        }

        return ExpenseClaimMapper.toResponse(claim);
    }

    public ExpenseClaimResponse approveClaim(UUID id) {

        ExpenseClaim claim = findClaimById(id);

        if (claim.getStatus() != EnumExpenseClaimStatus.SUBMITTED) {
            throw new InvalidExpenseClaimStateException("Only SUBMITTED claims can be approved");
        }

        claim.setStatus(EnumExpenseClaimStatus.APPROVED);
        claim.setApprovedAt(LocalDateTime.now());

        ExpenseClaim savedClaim = expenseClaimRepository.save(claim);

        return ExpenseClaimMapper.toResponse(savedClaim);
    }

    public ExpenseClaimResponse rejectClaim(UUID id, RejectExpenseClaimRequest request) {

        ExpenseClaim claim = findClaimById(id);

        if (claim.getStatus() != EnumExpenseClaimStatus.SUBMITTED) {
            throw new InvalidExpenseClaimStateException("Only SUBMITTED claims can be rejected");
        }

        claim.setStatus(EnumExpenseClaimStatus.REJECTED);
        claim.setRejectionReason(request.getReason());
        claim.setRejectedAt(LocalDateTime.now());

        ExpenseClaim savedClaim = expenseClaimRepository.save(claim);

        return ExpenseClaimMapper.toResponse(savedClaim);
    }

    // ===============================================================================================================
    // FINANCE services
    // ===============================================================================================================

    public List<ExpenseClaimResponse> getApprovedClaims() {
        return expenseClaimRepository.findByStatus(EnumExpenseClaimStatus.APPROVED)
                .stream()
                .map(ExpenseClaimMapper::toResponse)
                .toList();
    }

    public ExpenseClaimResponse getApprovedClaimById(UUID id) {

        ExpenseClaim claim = expenseClaimRepository.findById(id).orElseThrow(() ->new ExpenseClaimNotFoundException(id));

        if (claim.getStatus() != EnumExpenseClaimStatus.APPROVED) {
            throw new InvalidExpenseClaimStateException("Claim is not approved");
        }

        return ExpenseClaimMapper.toResponse(claim);
    }

    public ExpenseClaimResponse markClaimAsPaid(UUID id) {

        ExpenseClaim claim = findClaimById(id);

        if (claim.getStatus() != EnumExpenseClaimStatus.APPROVED) {
            throw new InvalidExpenseClaimStateException("Only APPROVED claims can be marked as paid");
        }

        claim.setStatus(EnumExpenseClaimStatus.PAID);
        claim.setPaidAt(LocalDateTime.now());

        ExpenseClaim savedClaim = expenseClaimRepository.save(claim);

        return ExpenseClaimMapper.toResponse(savedClaim);
    }

    // ===============================================================================================================
    // HELPER METHODS
    // ===============================================================================================================

    public List<ExpenseClaimResponse> getAllClaims() {
        return expenseClaimRepository.findAll()
                .stream()
                .map(ExpenseClaimMapper::toResponse)
                .toList();
    }

    public List<ExpenseClaimResponse> getClaimsByEmployee_Id(String identityProviderId) {
        AppUser employee = appUserService.getByIdentityProviderId(identityProviderId);

        return expenseClaimRepository
                .findByEmployee_Id(employee.getId())
                .stream()
                .map(ExpenseClaimMapper::toResponse)
                .toList();
    }

    public ExpenseClaim findClaimById(UUID id) {
        return expenseClaimRepository.findById(id)
                .orElseThrow(() -> new ExpenseClaimNotFoundException(id));
    }

    private ExpenseClaim findClaimByEmployee_Id(UUID id, String identityProviderId) {
        AppUser employee = appUserService.getByIdentityProviderId(identityProviderId);

        return expenseClaimRepository.findByIdAndEmployee_Id(id, employee.getId())
                .orElseThrow(() ->
                        new ExpenseClaimNotFoundException(id)
                );
    }

    private void publishReceiptFilesRemoved(Collection<ExpenseItem> items) {
        List<String> objectKeys = items.stream()
                .flatMap(item -> item.getReceipts().stream())
                .map(Receipt::getObjectKey)
                .toList();

        if (!objectKeys.isEmpty()) {
            eventPublisher.publishEvent(new ReceiptFilesRemovedEvent(objectKeys));
        }
    }

    public ExpenseClaimResponse getClaimById(UUID id) {
        ExpenseClaim claim = findClaimById(id);
        return ExpenseClaimMapper.toResponse(claim);
    }

    public ExpenseClaimResponse getClaimByEmployee_Id(UUID id, String identityProviderId) {
        AppUser employee = appUserService.getByIdentityProviderId(identityProviderId);

        ExpenseClaim claim = expenseClaimRepository.findByIdAndEmployee_Id(id, employee.getId())
                        .orElseThrow(() -> new ExpenseClaimNotFoundException(id));

        return ExpenseClaimMapper.toResponse(claim);
    }
}
