package com.nurulaqilahahmad.expense_reimbursement.repository;

import com.nurulaqilahahmad.expense_reimbursement.entity.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@DataJpaTest
class ExpenseClaimRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    private ExpenseClaimRepository expenseClaimRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Test
    void saveClaim_shouldPersistClaim() {
        AppUser employee = createEmployee();

        ExpenseClaim claim = new ExpenseClaim();
        claim.setTitle("Client Meeting");
        claim.setDescription("Travel expenses");
        claim.setStatus(EnumExpenseClaimStatus.DRAFT);
        claim.setTotalAmount(new BigDecimal("50.00"));
        claim.setEmployee(employee);

        ExpenseItem item = new ExpenseItem();
        item.setDescription("Taxi");
        item.setAmount(new BigDecimal("50.00"));
        item.setCategory(EnumExpenseCategory.TRANSPORT);
        item.setExpenseDate(LocalDate.now());
        item.setClaim(claim);

        claim.getItems().add(item);

        ExpenseClaim saved = expenseClaimRepository.saveAndFlush(claim);

        Optional<ExpenseClaim> result = expenseClaimRepository.findById(saved.getId());

        assertTrue(result.isPresent());
        assertEquals("Client Meeting", result.get().getTitle());
        assertEquals(EnumExpenseClaimStatus.DRAFT, result.get().getStatus());
    }

    @Test
    void findByIdAndEmployeeId_whenOwnedByEmployee_shouldReturnClaim() {
        AppUser employee = createEmployee();

        ExpenseClaim claim = new ExpenseClaim();
        claim.setTitle("Travel Claim");
        claim.setDescription("Travel expenses");
        claim.setStatus(EnumExpenseClaimStatus.DRAFT);
        claim.setTotalAmount(new BigDecimal("30.00"));
        claim.setEmployee(employee);

        ExpenseItem item = new ExpenseItem();
        item.setDescription("Taxi");
        item.setAmount(new BigDecimal("50.00"));
        item.setCategory(EnumExpenseCategory.TRANSPORT);
        item.setExpenseDate(LocalDate.now());
        item.setClaim(claim);

        claim.getItems().add(item);

        claim = expenseClaimRepository.saveAndFlush(claim);

        Optional<ExpenseClaim> result = expenseClaimRepository.findByIdAndEmployee_Id(claim.getId(), employee.getId());

        assertTrue(result.isPresent());
        assertEquals(claim.getId(), result.get().getId());
    }

    @Test
    void findByIdAndEmployeeId_whenNotOwner_shouldReturnEmpty() {

        AppUser employee1 = createEmployee();
        AppUser employee2 = createEmployee();

        ExpenseClaim claim = new ExpenseClaim();
        claim.setTitle("Employee 1 Claim");
        claim.setDescription("This claim is owned by Employee 1");
        claim.setStatus(EnumExpenseClaimStatus.DRAFT);
        claim.setTotalAmount(new BigDecimal("100.00"));
        claim.setEmployee(employee1);

        ExpenseItem item = new ExpenseItem();
        item.setDescription("Taxi");
        item.setAmount(new BigDecimal("50.00"));
        item.setCategory(EnumExpenseCategory.TRANSPORT);
        item.setExpenseDate(LocalDate.now());
        item.setClaim(claim);

        claim.getItems().add(item);

        claim = expenseClaimRepository.saveAndFlush(claim);

        Optional<ExpenseClaim> result =
                expenseClaimRepository.findByIdAndEmployee_Id(
                        claim.getId(),
                        employee2.getId()
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void findByEmployeeId_shouldReturnOnlyThatEmployeesClaims() {
        AppUser employee1 = createEmployee();
        AppUser employee2 = createEmployee();

        ExpenseClaim claim1 = new ExpenseClaim();
        claim1.setTitle("Claim A");
        claim1.setDescription("This claim is owned by Employee 1");
        claim1.setStatus(EnumExpenseClaimStatus.DRAFT);
        claim1.setTotalAmount(new BigDecimal("10.00"));
        claim1.setEmployee(employee1);

        ExpenseItem item1 = new ExpenseItem();
        item1.setDescription("Item A");
        item1.setAmount(new BigDecimal("50.00"));
        item1.setCategory(EnumExpenseCategory.TRANSPORT);
        item1.setExpenseDate(LocalDate.now());
        item1.setClaim(claim1);

        claim1.getItems().add(item1);

        ExpenseClaim claim2 = new ExpenseClaim();
        claim2.setTitle("Claim B");
        claim2.setDescription("This claim is owned by Employee 2");
        claim2.setStatus(EnumExpenseClaimStatus.DRAFT);
        claim2.setTotalAmount(new BigDecimal("20.00"));
        claim2.setEmployee(employee2);

        ExpenseItem item2 = new ExpenseItem();
        item2.setDescription("Item B");
        item2.setAmount(new BigDecimal("20.00"));
        item2.setCategory(EnumExpenseCategory.TRANSPORT);
        item2.setExpenseDate(LocalDate.now());
        item2.setClaim(claim2);

        claim2.getItems().add(item2);

        item2.setAmount(new BigDecimal("20.00"));
        item2.setCategory(EnumExpenseCategory.TRANSPORT);
        item2.setExpenseDate(LocalDate.now());
        item2.setClaim(claim2);

        claim2.getItems().add(item2);

        expenseClaimRepository.save(claim1);
        expenseClaimRepository.save(claim2);

        expenseClaimRepository.flush();

        var results = expenseClaimRepository.findByEmployee_Id(employee1.getId());

        assertEquals(1, results.size());

        assertEquals(
                employee1.getId(),
                results.get(0)
                        .getEmployee()
                        .getId()
        );
    }

    @Test
    void findByStatus_shouldReturnOnlyMatchingClaims() {
        AppUser employee = createEmployee();

        ExpenseClaim submitted = new ExpenseClaim();
        submitted.setTitle("Submitted Claim");
        submitted.setDescription("This claim is submitted");
        submitted.setStatus(EnumExpenseClaimStatus.SUBMITTED);
        submitted.setTotalAmount(new BigDecimal("50.00"));
        submitted.setEmployee(employee);

        ExpenseItem item1 = new ExpenseItem();
        item1.setDescription("Dinner");
        item1.setAmount(new BigDecimal("50.00"));
        item1.setCategory(EnumExpenseCategory.TRANSPORT);
        item1.setExpenseDate(LocalDate.now());
        item1.setClaim(submitted);

        submitted.getItems().add(item1);

        ExpenseClaim draft = new ExpenseClaim();
        draft.setTitle("Draft Claim");
        draft.setDescription("This claim is a draft");
        draft.setStatus(EnumExpenseClaimStatus.DRAFT);
        draft.setTotalAmount(new BigDecimal("30.00"));
        draft.setEmployee(employee);

        ExpenseItem item2 = new ExpenseItem();
        item2.setDescription("Lunch");
        item2.setAmount(new BigDecimal("30.00"));
        item2.setCategory(EnumExpenseCategory.OTHER);
        item2.setExpenseDate(LocalDate.now());
        item2.setClaim(draft);

        draft.getItems().add(item2);

        expenseClaimRepository.save(submitted);
        expenseClaimRepository.save(draft);
        expenseClaimRepository.flush();

        var results = expenseClaimRepository.findByStatus(EnumExpenseClaimStatus.SUBMITTED);
        assertEquals(1, results.size());
        assertEquals(EnumExpenseClaimStatus.SUBMITTED, results.get(0).getStatus());
    }

    @Test
    void saveClaim_withItems_shouldCascadeAndPersistItems() {
        AppUser employee = createEmployee();

        ExpenseClaim claim = new ExpenseClaim();
        claim.setTitle("Travel Claim");
        claim.setDescription("Travel expenses");
        claim.setStatus(EnumExpenseClaimStatus.DRAFT);
        claim.setTotalAmount(new BigDecimal("75.00"));
        claim.setEmployee(employee);

        ExpenseItem item = new ExpenseItem();
        item.setDescription("Grab");
        item.setAmount(new BigDecimal("75.00"));
        item.setExpenseDate(LocalDate.now());
        item.setCategory(EnumExpenseCategory.TRANSPORT);

        item.setClaim(claim);

        claim.setItems(List.of(item));

        ExpenseClaim saved = expenseClaimRepository.saveAndFlush(claim);
        ExpenseClaim loaded = expenseClaimRepository.findById(saved.getId()).orElseThrow();
        assertEquals(1, loaded.getItems().size());
        assertEquals("Grab", loaded.getItems().get(0).getDescription());
    }

    private AppUser createEmployee() {
        AppUser employee = new AppUser();

        employee.setIdentityProviderId("keycloak-employee-" + UUID.randomUUID());
        employee.setUsername("employee-" + UUID.randomUUID());
        employee.setEmail(UUID.randomUUID() + "@example.com");
        employee.setFirstName("Test");
        employee.setLastName("Employee");
        employee.setRole(EnumUserRole.EMPLOYEE);

        return appUserRepository.saveAndFlush(employee);
    }
}