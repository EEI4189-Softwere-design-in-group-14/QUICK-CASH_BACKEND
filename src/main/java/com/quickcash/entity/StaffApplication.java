package com.quickcash.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "staff_applications")
public class StaffApplication {

    public enum Status {
        PENDING,
        APPROVED,
        REJECTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 100)
    public String fullName;

    @Column(nullable = false, unique = true)
    public String email;

    @Column(nullable = false, unique = true, length = 15)
    public String phone;

    @Column(nullable = false, unique = true, length = 12)
    public String nic;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Role requestedRole;

    @Column(length = 100)
    public String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Status status = Status.PENDING;

    @Column(nullable = false, updatable = false)
    public Instant submittedAt = Instant.now();

    public Instant reviewedAt;

    public Long reviewerId;

    @Column(length = 500)
    public String reason;

    public Long approvedUserId;
}