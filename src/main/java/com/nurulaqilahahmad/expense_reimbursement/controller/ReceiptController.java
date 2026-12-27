package com.nurulaqilahahmad.expense_reimbursement.controller;

import com.nurulaqilahahmad.expense_reimbursement.dto.response.ReceiptResponse;
import com.nurulaqilahahmad.expense_reimbursement.dto.response.ReceiptUrlResponse;
import com.nurulaqilahahmad.expense_reimbursement.service.ReceiptService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ReceiptController {

    private static final List<String> REVIEWER_AUTHORITIES = List.of("ROLE_MANAGER", "ROLE_FINANCE");

    private final ReceiptService receiptService;

    public ReceiptController(ReceiptService receiptService) {
        this.receiptService = receiptService;
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    @PostMapping(path = "/claims/{claimId}/items/{itemId}/receipts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReceiptResponse> uploadReceipt(
            @PathVariable UUID claimId,
            @PathVariable UUID itemId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt
    ) {
        ReceiptResponse response = receiptService.uploadReceipt(claimId, itemId, file, jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER', 'FINANCE')")
    @GetMapping("/receipts/{receiptId}/url")
    public ResponseEntity<ReceiptUrlResponse> getReceiptUrl(
            @PathVariable UUID receiptId,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication
    ) {
        boolean reviewer = authentication.getAuthorities().stream()
                .anyMatch(authority -> REVIEWER_AUTHORITIES.contains(authority.getAuthority()));

        return ResponseEntity.ok(receiptService.getReceiptUrl(receiptId, jwt.getSubject(), reviewer));
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    @DeleteMapping("/receipts/{receiptId}")
    public ResponseEntity<Void> deleteReceipt(@PathVariable UUID receiptId, @AuthenticationPrincipal Jwt jwt) {
        receiptService.deleteReceipt(receiptId, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
