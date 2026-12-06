package com.quickcash.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="borrower_notification_preferences")
public class BorrowerNotificationPreferences {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch=FetchType.LAZY,optional=false)
    @JoinColumn(name="user_id",nullable=false,unique=true)
    private User user;
    @Column(nullable=false) private boolean loanUpdates=true;
    @Column(nullable=false) private boolean paymentReminders=true;
    @Column(nullable=false) private boolean paymentNotifications=true;
    @Column(nullable=false) private boolean smsAlerts=false;
    private LocalDateTime updatedAt;
    @PrePersist @PreUpdate public void touch(){updatedAt=LocalDateTime.now();}
    public Long getId(){return id;}
    public User getUser(){return user;}
    public void setUser(User user){this.user=user;}
    public boolean isLoanUpdates(){return loanUpdates;}
    public void setLoanUpdates(boolean v){loanUpdates=v;}
    public boolean isPaymentReminders(){return paymentReminders;}
    public void setPaymentReminders(boolean v){paymentReminders=v;}
    public boolean isPaymentNotifications(){return paymentNotifications;}
    public void setPaymentNotifications(boolean v){paymentNotifications=v;}
    public boolean isSmsAlerts(){return smsAlerts;}
    public void setSmsAlerts(boolean v){smsAlerts=v;}
    public LocalDateTime getUpdatedAt(){return updatedAt;}
}
