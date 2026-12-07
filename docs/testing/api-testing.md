# QuickCash - API Testing Documentation

## 1. Objective

The objective of API testing is to verify the functionality,
security, reliability and accuracy of the QuickCash backend.

## 2. Testing Tools

- Postman
- Maven
- JUnit
- Spring Boot Test
- MySQL
- GitHub Actions

## 3. Test Environment

- Backend: Java 21 and Spring Boot
- Database: MySQL
- Base URL: http://localhost:8080/api
- Authentication: JWT
- Data Format: JSON

## 4. API Test Scenarios

| ID | API Function | Expected Result |
|---|---|---|
| API-01 | Valid login | JWT token returned |
| API-02 | Invalid login | Authentication rejected |
| API-03 | Protected API without token | Unauthorized access rejected |
| API-04 | Invalid user role | Access denied |
| API-05 | Borrower registration | Borrower created |
| API-06 | Loan application | Application saved |
| API-07 | Loan approval | Loan status updated |
| API-08 | Loan disbursement | Loan activated |
| API-09 | Collector assignment | Collector successfully assigned |
| API-10 | Borrower search | Matching borrowers returned |
| API-11 | Payment collection | Payment recorded |
| API-12 | Invalid payment amount | Validation error returned |
| API-13 | Duplicate payment | Duplicate transaction prevented |
| API-14 | PDF receipt | Receipt generated |
| API-15 | Manager reports | Report data returned |
| API-16 | Offline synchronization | Pending payments synchronized |
| API-17 | Payment notification | Notification record created |
| API-18 | Installment reminder | Reminder generated |

## 5. HTTP Response Validation

| Status Code | Meaning |
|---|---|
| 200 | Successful request |
| 201 | Resource created |
| 400 | Invalid request |
| 401 | Unauthorized access |
| 403 | Forbidden access |
| 404 | Resource not found |
| 500 | Internal server error |

## 6. Automated Test Execution

Run backend tests using:

    mvn clean test

Test execution reports can be reviewed in:

    target/surefire-reports/

## 7. Security Validation

- Validate JWT authentication.
- Verify role-based access control.
- Reject unauthorized requests.
- Validate user inputs.
- Protect sensitive user information.
- Prevent duplicate payment transactions.

## 8. Result Documentation

Actual API responses, execution results and supporting
evidence must be recorded after test execution.

Shared team evidence must identify the original tester
and relevant Jira issue where available.
