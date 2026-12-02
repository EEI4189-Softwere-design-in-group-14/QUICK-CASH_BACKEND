package com.quickcash.dto;

import com.quickcash.entity.Guarantor;
import com.quickcash.entity.Loan;
import com.quickcash.entity.User;

public class ManagerLoanResponse extends LoanResponse {

    private final Long assignedCollectorUserId;
    private final String assignedCollectorName;

    public ManagerLoanResponse(
            Loan loan,
            Guarantor guarantor
    ) {

        super(loan, guarantor);

        User collector = loan.getAssignedCollector();

        this.assignedCollectorUserId =
                collector == null
                        ? null
                        : collector.getUserId();

        this.assignedCollectorName =
                collector == null
                        ? null
                        : collector.getFullName();
    }

    public Long getAssignedCollectorUserId() {
        return assignedCollectorUserId;
    }

    public String getAssignedCollectorName() {
        return assignedCollectorName;
    }
}