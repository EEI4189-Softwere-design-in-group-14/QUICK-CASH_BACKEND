
package com.quickcash.service;

import com.quickcash.entity.*;
import com.quickcash.repository.InstallmentReminderLogRepository;
import com.quickcash.repository.NotificationRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@Rollback
class InstallmentReminderServiceTest {

    @Autowired
    private InstallmentReminderService reminderService;

    @Autowired
    private InstallmentReminderLogRepository reminderLogRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void testDueAndOverdueReminders() {

        // STEP 1: Create test user.
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 10);

        User user = new User();
        user.setFullName("Test Borrower");
        user.setEmail("borrower-" + uniqueId + "@example.invalid");
        user.setPhone(String.format(
                "07%08d",
                ThreadLocalRandom.current().nextInt(100_000_000)
        ));
        user.setPassword("test-only-unused-password");
        user.setRole(Role.BORROWER);
        user.setStatus(UserStatus.ACTIVE);

        entityManager.persist(user);

        // STEP 2: Create approved borrower.
        Borrower borrower = new Borrower();
        borrower.setUser(user);
        borrower.setBorrowerCode("BR-TEST-" + uniqueId);
        borrower.setNic(String.format(
                "%012d",
                ThreadLocalRandom.current()
                        .nextLong(1_000_000_000_000L)
        ));
        borrower.setAddress("Test Address");
        borrower.setStatus(BorrowerStatus.APPROVED);

        entityManager.persist(borrower);

        // STEP 3: Create active loan.
        Loan loan = new Loan();
        loan.setBorrower(borrower);
        loan.setLoanCode("LN-TEST-" + uniqueId);
        loan.setRequestedAmount(new BigDecimal("10000.00"));
        loan.setApprovedAmount(new BigDecimal("10000.00"));
        loan.setOutstandingBalance(new BigDecimal("10000.00"));
        loan.setInterestRate(new BigDecimal("10.00"));
        loan.setPurpose("Reminder testing");
        loan.setRepaymentMonths(10);
        loan.setStatus(LoanStatus.ACTIVE);

        entityManager.persist(loan);

        // STEP 4: Create unpaid installment.
        LoanInstallment installment = new LoanInstallment();
        installment.setLoan(loan);
        installment.setInstallmentNumber(1);
        installment.setDueDate(LocalDate.of(2026, 11, 22));
        installment.setPrincipalDue(new BigDecimal("1000.00"));
        installment.setPaidAmount(BigDecimal.ZERO);

        entityManager.persist(installment);
        entityManager.flush();

        Long installmentId = installment.getInstallmentId();
        Long borrowerUserId = user.getUserId();

        assertNotNull(installmentId);
        assertNotNull(borrowerUserId);

        // STEP 5: Check due reminder.
        reminderService.processReminders(
                LocalDate.of(2026, 11, 20)
        );

        entityManager.flush();

        boolean dueReminderCreated =
                reminderLogRepository
                        .existsByInstallmentInstallmentIdAndReminderType(
                                installmentId,
                                NotificationType.PAYMENT_DUE_REMINDER
                        );

        assertTrue(
                dueReminderCreated,
                "Due reminder was not created"
        );

        // STEP 6: Verify duplicate prevention.
        reminderService.processReminders(
                LocalDate.of(2026, 11, 20)
        );

        entityManager.flush();

        long dueCount = reminderLogRepository.findAll()
                .stream()
                .filter(log ->
                        log.getInstallment()
                                .getInstallmentId()
                                .equals(installmentId)
                                && log.getReminderType()
                                == NotificationType.PAYMENT_DUE_REMINDER
                )
                .count();

        assertEquals(
                1L,
                dueCount,
                "Duplicate due reminder detected"
        );

        // STEP 7: Check overdue reminder.
        reminderService.processReminders(
                LocalDate.of(2026, 11, 24)
        );

        entityManager.flush();

        boolean overdueReminderCreated =
                reminderLogRepository
                        .existsByInstallmentInstallmentIdAndReminderType(
                                installmentId,
                                NotificationType.PAYMENT_OVERDUE
                        );

        assertTrue(
                overdueReminderCreated,
                "Overdue reminder was not created"
        );

        // STEP 8: Verify borrower notifications.
        var notifications =
                notificationRepository
                        .findByRecipient_UserIdOrderByCreatedAtDesc(
                                borrowerUserId
                        );

        assertTrue(
                notifications.stream().anyMatch(
                        n -> n.getType()
                                == NotificationType.PAYMENT_DUE_REMINDER
                ),
                "Borrower due notification missing"
        );

        assertTrue(
                notifications.stream().anyMatch(
                        n -> n.getType()
                                == NotificationType.PAYMENT_OVERDUE
                ),
                "Borrower overdue notification missing"
        );

        System.out.println(
                "QUICKCASH REMINDER TEST PASSED"
        );
        System.out.println(
                "Due reminder created successfully"
        );
        System.out.println(
                "Duplicate reminder prevented"
        );
        System.out.println(
                "Overdue reminder created successfully"
        );
        System.out.println(
                "Borrower notifications verified"
        );
    }
}
