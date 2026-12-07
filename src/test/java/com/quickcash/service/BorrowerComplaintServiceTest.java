package com.quickcash.service;

import com.quickcash.dto.BorrowerComplaintDtos;
import com.quickcash.entity.*;
import com.quickcash.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BorrowerComplaintServiceTest {
    private final UserRepository users=mock(UserRepository.class);
    private final BorrowerComplaintRepository complaints=mock(BorrowerComplaintRepository.class);
    private final BorrowerComplaintEvidenceRepository evidence=mock(BorrowerComplaintEvidenceRepository.class);
    private final AuditService audit=mock(AuditService.class);
    private final BorrowerComplaintService service=new BorrowerComplaintService(users,complaints,evidence,audit);
    private User current;

    @BeforeEach void setup(){
        current=new User();current.setUserId(10L);current.setRole(Role.BORROWER);
        current.setStatus(UserStatus.ACTIVE);current.setEmail("borrower1@example.test");
        when(users.findByEmail("borrower1@example.test")).thenReturn(Optional.of(current));
    }
    @Test void anotherBorrowersComplaintIsInvisible(){
        when(complaints.findByComplaintIdAndUser_UserId(33L,10L)).thenReturn(Optional.empty());
        var ex=assertThrows(ResponseStatusException.class,
            ()->service.detail("borrower1@example.test",33L));
        assertEquals(404,ex.getStatusCode().value());
        verify(complaints).findByComplaintIdAndUser_UserId(33L,10L);
    }
    @Test void cannotAddEvidenceToAnotherBorrowersComplaint(){
        var ex=assertThrows(ResponseStatusException.class,
            ()->service.upload("borrower1@example.test",77L,null));
        assertEquals(404,ex.getStatusCode().value());
        verifyNoInteractions(evidence);
    }
}
