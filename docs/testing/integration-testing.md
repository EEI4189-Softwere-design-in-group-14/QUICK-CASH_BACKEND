# QuickCash - Integration Testing

## 1. Objective

The objective of integration testing is to verify that
the frontend, backend and database work together correctly.

## 2. System Architecture

Flutter Frontend
        |
        | REST API / JSON / JWT
        |
Spring Boot Backend
        |
        | JPA / Hibernate
        |
MySQL Database

## 3. Integration Test Cases

| Test ID | Integration Scenario | Expected Result |
|---|---|---|
| IT-01 | Frontend to authentication API | User login is successful |
| IT-02 | Backend to MySQL | Database connection established |
| IT-03 | Borrower registration to database | Borrower information saved |
| IT-04 | Loan application to backend | Loan application recorded |
| IT-05 | Manager loan approval | Loan status updated in database |
| IT-06 | Loan disbursement | Approved loan activated |
| IT-07 | Collector assignment | Assigned loan displayed to collector |
| IT-08 | Payment collection | Payment saved in database |
| IT-09 | Payment and loan balance | Outstanding balance updated |
| IT-10 | Payment and PDF receipt | Correct receipt generated |
| IT-11 | Offline payment storage | Payment saved locally |
| IT-12 | Offline payment synchronization | Pending payment uploaded |
| IT-13 | Duplicate payment prevention | Duplicate transaction prevented |
| IT-14 | Manager reports and database | Accurate report data displayed |
| IT-15 | Payment and SMS notification | Notification record created |
| IT-16 | Installment reminder service | Reminder generated |
| IT-17 | Role-based API access | Unauthorized requests rejected |
| IT-18 | Backend connection failure | Appropriate error message displayed |

## 4. End-to-End Testing Workflow

1. Register a borrower.
2. Submit a loan application.
3. Review the application as a manager.
4. Approve and disburse the loan.
5. Assign a collector.
6. Record a loan repayment.
7. Generate the payment receipt.
8. Verify the updated outstanding balance.
9. Check the manager reports.

## 5. Testing Tools

- Flutter
- Android Emulator
- Spring Boot
- MySQL
- Postman
- JUnit
- Maven
- GitHub Actions

## 6. Acceptance Criteria

- Frontend and backend communicate correctly.
- Database records are updated accurately.
- Payment transactions maintain data consistency.
- Offline payments synchronize without duplication.
- Unauthorized operations are prevented.
- System errors are handled appropriately.

## 7. Evidence and Results

Actual integration test results, screenshots and
execution logs are maintained in the test execution
report and relevant Jira issues.
