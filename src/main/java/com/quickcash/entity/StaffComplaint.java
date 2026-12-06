package com.quickcash.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "staff_complaints")
public class StaffComplaint {

    public enum Status {
        OPEN,
        INVESTIGATING,
        RESOLVED,
        DISMISSED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false)
    public Long staffUserId;

    @Column(nullable = false)
    public Long complainantUserId;

    @Column(nullable = false, length = 100)
    public String category;

    @Column(nullable = false, length = 2000)
    public String description;

    @Column(length = 500)
    public String evidenceReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Status status = Status.OPEN;

    @Column(nullable = false, updatable = false)
    public Instant createdAt = Instant.now();

    public Instant reviewedAt;

    public Long reviewerId;

    @Column(length = 1000)
    public String reviewNotes;
}