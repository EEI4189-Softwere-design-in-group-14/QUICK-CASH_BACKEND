package com.quickcash.controller;

import com.quickcash.dto.BorrowerComplaintDtos;
import com.quickcash.entity.BorrowerComplaintEvidence;
import com.quickcash.service.BorrowerComplaintService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/borrower/complaints")
@PreAuthorize("hasRole('BORROWER')")
public class BorrowerComplaintController {
    private final BorrowerComplaintService service;
    public BorrowerComplaintController(BorrowerComplaintService service){this.service=service;}
    @PostMapping public ResponseEntity<BorrowerComplaintDtos.Response> submit(Principal p,@Valid @RequestBody BorrowerComplaintDtos.Create req){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(p.getName(),req));
    }
    @GetMapping public List<BorrowerComplaintDtos.Response> mine(Principal p){return service.mine(p.getName());}
    @GetMapping("/{complaintId}") public BorrowerComplaintDtos.Response detail(Principal p,@PathVariable Long complaintId){
        return service.detail(p.getName(),complaintId);
    }
    @PostMapping(value="/{complaintId}/evidence",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BorrowerComplaintDtos.Evidence> upload(Principal p,@PathVariable Long complaintId,
          @RequestParam("file") MultipartFile file){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.upload(p.getName(),complaintId,file));
    }
    @GetMapping("/{complaintId}/evidence/{evidenceId}")
    public ResponseEntity<byte[]> download(Principal p,@PathVariable Long complaintId,@PathVariable Long evidenceId){
        BorrowerComplaintEvidence e=service.attachment(p.getName(),complaintId,evidenceId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(e.getContentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(e.getFileName()).build().toString())
            .header("X-Content-Type-Options","nosniff").body(e.getData());
    }
}
