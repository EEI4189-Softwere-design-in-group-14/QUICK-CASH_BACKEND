# QuickCash - Test Execution Results

## 1. Project Information

- Project: QuickCash - Smart Loan Management System
- Group: 14
- Milestone: Final Project Testing
- Testing and Documentation Lead: Thibiripola
- Report Date: 07 December 2026

## 2. Testing Environment

- Java 21
- Spring Boot
- Flutter and Dart
- MySQL
- Android Emulator
- Maven and JUnit
- Postman

## 3. Previously Recorded Team Test Results

| Test ID | Test Scenario | Recorded Result | Status |
|---|---|---|---|
| TR-01 | Manager authentication | Manager login successful | PASS |
| TR-02 | Offline payment storage | Payment saved locally | PASS |
| TR-03 | Offline payment recovery | Pending payment recovered | PASS |
| TR-04 | Payment synchronization | Offline payment synchronized | PASS |
| TR-05 | Duplicate payment prevention | Duplicate transaction prevented | PASS |
| TR-06 | Installment reminder | Automated test successful | PASS |
| TR-07 | SMS notification monitor | Notification record displayed | PASS |
| TR-08 | Actual SMS delivery | Notification status remained PENDING | PENDING |

## 4. Jira Traceability

| Jira Issue | Testing Area | Recorded Result |
|---|---|---|
| KAN-138 | Offline payment and duplicate prevention | PASS |
| KAN-139 | Manager authentication and functional testing | Evidence available |
| KAN-177 | Automated installment reminder testing | PASS |
| KAN-172 | SMS notification monitoring | PENDING delivery |

## 5. Additional Functional Evidence

Previously collected team evidence covers:

- Borrower and loan approval
- Manager reports
- PDF receipt generation
- Manager authentication
- Offline payment synchronization

These results must be revalidated against the final
integrated application before final acceptance.

## 6. Automated Testing History

Previous backend development test runs recorded
successful Maven builds, including a run with 97 tests.

This historical result does not represent a new test
execution against the final merged version.

## 7. Test Status Definitions

- PASS: Expected result achieved.
- FAIL: Expected result not achieved.
- PENDING: Further verification required.
- BLOCKED: Testing cannot continue due to a dependency.
- NOT RUN: Test has not been executed.

## 8. Evidence and Attribution

Test execution logs and screenshots are maintained
as supporting evidence in GitHub and Jira.

This report consolidates previously recorded team
testing results. Individual tester attribution must
be retained where available.

## 9. Conclusion

Previously recorded testing demonstrates successful
operation of several core QuickCash functionalities.

Final regression testing and verification of pending
features are required before final system acceptance.
