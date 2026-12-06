package com.quickcash.entity;

import jakarta.persistence.*;

@Entity
@Table(name="borrower_complaint_evidence")
public class BorrowerComplaintEvidence {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long evidenceId;
    @ManyToOne(fetch=FetchType.LAZY,optional=false)
    @JoinColumn(name="complaint_id",nullable=false) private BorrowerComplaint complaint;
    @Column(nullable=false,length=180) private String fileName;
    @Column(nullable=false,length=40) private String contentType;
    @Column(nullable=false) private long size;
    @Lob @Basic(fetch=FetchType.LAZY) @Column(nullable=false,columnDefinition="LONGBLOB") private byte[] data;
    public Long getEvidenceId(){return evidenceId;}
    public BorrowerComplaint getComplaint(){return complaint;}
    public void setComplaint(BorrowerComplaint v){complaint=v;}
    public String getFileName(){return fileName;}
    public void setFileName(String v){fileName=v;}
    public String getContentType(){return contentType;}
    public void setContentType(String v){contentType=v;}
    public long getSize(){return size;}
    public void setSize(long v){size=v;}
    public byte[] getData(){return data;}
    public void setData(byte[] v){data=v;}
}
