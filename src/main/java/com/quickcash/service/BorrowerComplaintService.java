package com.quickcash.service;

import com.quickcash.dto.BorrowerComplaintDtos;
import com.quickcash.entity.*;
import com.quickcash.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;

@Service
public class BorrowerComplaintService {
    private static final int MAX_EVIDENCE=2_000_000;
    private final UserRepository users;
    private final BorrowerComplaintRepository complaints;
    private final BorrowerComplaintEvidenceRepository evidence;
    private final AuditService audit;
    public BorrowerComplaintService(UserRepository users,BorrowerComplaintRepository complaints,
                                    BorrowerComplaintEvidenceRepository evidence,AuditService audit){
        this.users=users;this.complaints=complaints;this.evidence=evidence;this.audit=audit;
    }
    private User borrower(String email){
        User u=users.findByEmail(email).orElseThrow(()->new ResponseStatusException(HttpStatus.FORBIDDEN,"Borrower required"));
        if(u.getRole()!=Role.BORROWER||u.getStatus()!=UserStatus.ACTIVE)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Active borrower required");
        return u;
    }
    private BorrowerComplaint owned(User u,Long id){
        return complaints.findByComplaintIdAndUser_UserId(id,u.getUserId())
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Complaint not found"));
    }
    private BorrowerComplaintDtos.Response map(BorrowerComplaint c){
        var attachments=evidence.findByComplaint_ComplaintIdOrderByEvidenceIdAsc(c.getComplaintId()).stream()
            .map(e->new BorrowerComplaintDtos.Evidence(e.getEvidenceId(),e.getFileName(),e.getContentType(),e.getSize())).toList();
        return BorrowerComplaintDtos.Response.from(c,attachments);
    }
    @Transactional
    public BorrowerComplaintDtos.Response create(String email,BorrowerComplaintDtos.Create req){
        User u=borrower(email);
        BorrowerComplaint c=new BorrowerComplaint();c.setUser(u);
        c.setCategory(req.category().trim());c.setSubject(req.subject().trim());c.setDescription(req.description().trim());
        c=complaints.saveAndFlush(c);
        audit.record(u,AuditAction.BORROWER_COMPLAINT_CREATED,"BORROWER_COMPLAINT",c.getComplaintId(),null,"Borrower complaint submitted");
        return map(c);
    }
    @Transactional(readOnly=true)
    public List<BorrowerComplaintDtos.Response> mine(String email){
        User u=borrower(email);
        return complaints.findByUser_UserIdOrderByComplaintIdDesc(u.getUserId()).stream().map(this::map).toList();
    }
    @Transactional(readOnly=true)
    public BorrowerComplaintDtos.Response detail(String email,Long id){return map(owned(borrower(email),id));}

    @Transactional
    public BorrowerComplaintDtos.Evidence upload(String email,Long id,MultipartFile file) {
        User u=borrower(email);BorrowerComplaint c=owned(u,id);
        if(!"OPEN".equals(c.getStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Complaint is not open");
        if(file==null||file.isEmpty()||file.getSize()>MAX_EVIDENCE)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Evidence must be 1 byte to 2MB");
        byte[] bytes;
        try {bytes=file.getBytes();} catch(IOException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Cannot read attachment");}
        if(bytes.length==0||bytes.length>MAX_EVIDENCE) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid attachment size");
        String mime=detect(bytes);
        if(mime==null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Only PDF, JPEG and PNG are supported");
        String name=Optional.ofNullable(file.getOriginalFilename()).orElse("attachment")
            .replace('\\','/').replaceAll(".*/","").replaceAll("[^a-zA-Z0-9._-]","_");
        if(name.length()>180) name=name.substring(name.length()-180);
        if(name.isBlank()) name="attachment";
        BorrowerComplaintEvidence attachment=new BorrowerComplaintEvidence();
        attachment.setComplaint(c);attachment.setFileName(name);attachment.setContentType(mime);
        attachment.setSize(bytes.length);attachment.setData(bytes);
        var saved=evidence.save(attachment);
        audit.record(u,AuditAction.BORROWER_COMPLAINT_EVIDENCE_ADDED,"BORROWER_COMPLAINT",id,null,"Borrower evidence uploaded");
        return new BorrowerComplaintDtos.Evidence(saved.getEvidenceId(),saved.getFileName(),saved.getContentType(),saved.getSize());
    }
    private String detect(byte[] b){
        if(b.length>=5 && b[0]=='%' && b[1]=='P' && b[2]=='D' && b[3]=='F' && b[4]=='-') return "application/pdf";
        if(b.length>=8 && (b[0]&255)==137 && b[1]=='P' && b[2]=='N' && b[3]=='G' && (b[4]&255)==13 && (b[5]&255)==10 && (b[6]&255)==26 && (b[7]&255)==10) return "image/png";
        if(b.length>=3 && (b[0]&255)==255 && (b[1]&255)==216 && (b[2]&255)==255) return "image/jpeg";
        return null;
    }
    @Transactional(readOnly=true)
    public BorrowerComplaintEvidence attachment(String email,Long id,Long evidenceId){
        owned(borrower(email),id);
        return evidence.findByEvidenceIdAndComplaint_ComplaintId(evidenceId,id)
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Evidence not found"));
    }
}
