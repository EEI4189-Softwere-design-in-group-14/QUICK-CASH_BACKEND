package com.quickcash.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="borrower_complaints",indexes={@Index(name="idx_borrower_complaints_user",columnList="user_id")})
public class BorrowerComplaint {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long complaintId;
    @ManyToOne(fetch=FetchType.LAZY,optional=false)
    @JoinColumn(name="user_id",nullable=false)
    private User user;
    @Column(nullable=false,length=40) private String category;
    @Column(nullable=false,length=150) private String subject;
    @Column(nullable=false,length=5000) private String description;
    @Column(nullable=false,length=25) private String status="OPEN";
    @Column(length=5000) private String ownerResponse;
    @Column(nullable=false,updatable=false) private LocalDateTime createdAt;
    @PrePersist public void onCreate(){createdAt=LocalDateTime.now();}
    public Long getComplaintId(){return complaintId;}
    public User getUser(){return user;}
    public void setUser(User u){user=u;}
    public String getCategory(){return category;}
    public void setCategory(String v){category=v;}
    public String getSubject(){return subject;}
    public void setSubject(String v){subject=v;}
    public String getDescription(){return description;}
    public void setDescription(String v){description=v;}
    public String getStatus(){return status;}
    public String getOwnerResponse(){return ownerResponse;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}
