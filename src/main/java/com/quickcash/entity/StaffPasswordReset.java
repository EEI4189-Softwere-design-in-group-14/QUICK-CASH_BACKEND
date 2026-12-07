package com.quickcash.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "staff_password_resets")
public class StaffPasswordReset {

    @Id
    public Long userId;

    @Column(
            nullable = false,
            unique = true,
            length = 64
    )
    public String tokenHash;

    @Column(nullable = false)
    public Instant expiresAt;
}