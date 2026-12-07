# QuickCash - System Test Cases

## Project Information

- Project: QuickCash - Smart Loan Management System
- Group: 14
- Testing and Documentation Lead: Thibiripola
- Testing Scope: Functional, API, Security and Integration Testing

## 1. Authentication and Security Testing

| Test ID | Test Scenario | Expected Result |
|---|---|---|
| TC-01 | Login with valid credentials | User accesses the correct dashboard |
| TC-02 | Login with invalid password | Access denied with an error message |
| TC-03 | Access protected API without JWT | Unauthorized request rejected |
| TC-04 | Access unauthorized role functions | Access denied |
| TC-05 | User logout | User returns to login screen |

## 2. Borrower Module Testing

| Test ID | Test Scenario | Expected Result |
|---|---|---|
| TC-06 | Register a new borrower | Borrower account created |
| TC-07 | Submit incomplete registration | Validation error displayed |
| TC-08 | Submit loan application | Application saved successfully |
| TC-09 | Submit guarantor details | Guarantor details saved |
| TC-10 | View loan details | Correct loan information displayed |
| TC-11 | View repayment schedule | Correct installments displayed |
| TC-12 | View payment history | Previous payments displayed |

## 3. Manager Module Testing

| Test ID | Test Scenario | Expected Result |
|---|---|---|
| TC-13 | Open manager dashboard | Dashboard statistics displayed |
| TC-14 | Approve loan application | Loan status updated |
| TC-15 | Reject loan application | Loan marked as rejected |
| TC-16 | Disburse approved loan | Loan activated |
| TC-17 | Assign collector | Collector assigned successfully |
| TC-18 | Generate financial reports | Correct report displayed |
| TC-19 | Bank reconciliation | Transaction records reconciled |

## 4. Collector Module Testing

| Test ID | Test Scenario | Expected Result |
|---|---|---|
| TC-20 | Search borrower | Matching borrower displayed |
| TC-21 | View assigned loans | Assigned loans displayed |
| TC-22 | Record valid payment | Payment saved successfully |
| TC-23 | Enter invalid payment amount | Validation error displayed |
| TC-24 | Generate PDF receipt | Correct receipt generated |
| TC-25 | Submit duplicate payment | Duplicate payment prevented |
| TC-26 | Record offline payment | Payment stored locally |
| TC-27 | Restore internet connection | Offline payment synchronized |

## 5. Database and Integration Testing

| Test ID | Test Scenario | Expected Result |
|---|---|---|
| TC-28 | Connect backend to MySQL | Connection established |
| TC-29 | Save borrower information | Database record created |
| TC-30 | Record loan repayment | Outstanding balance updated |
| TC-31 | Connect frontend to backend | API data displayed correctly |
| TC-32 | Handle unavailable backend | Appropriate error displayed |

## 6. Notification Testing

| Test ID | Test Scenario | Expected Result |
|---|---|---|
| TC-33 | Record payment notification | Notification record created |
| TC-34 | Execute installment reminder | Reminder generated |
| TC-35 | View SMS monitor | Notification status displayed |

## 7. Test Execution

Actual results, execution dates, tester details,
defects and supporting evidence will be recorded
in the test execution report.

Test status: PASS, FAIL, BLOCKED or NOT RUN.
