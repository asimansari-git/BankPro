package com.screenprog.application.staff;

import com.screenprog.application.auth.AuthService;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Service managing bank staff onboarding and directory lookups.
 */
@Service
public class StaffService {

    private final StaffRepository staffRepository;
    private final AuthService authService;

    public StaffService(StaffRepository staffRepository, AuthService authService) {
        this.staffRepository = staffRepository;
        this.authService = authService;
    }

    /**
     * Persists a new staff member and registers their login credentials via {@link AuthService}.
     *
     * @param staff {@link Staff} entity to create
     * @return persisted {@link Staff} entity
     */
    @Transactional
    public Staff addStaff(Staff staff) {
        String encodedPass = authService.register(staff.toUser()).getPassword();
        staff.setPassword(encodedPass);
        return staffRepository.save(staff);
    }

    /**
     * Retrieves a staff member by ID.
     *
     * @param id staff ID
     * @return {@link Staff} entity, or {@code null} if not found
     */
    public Staff getStaff(Long id) {
        return staffRepository.findById(id).orElse(null);
    }

    /**
     * Returns a paginated list of staff members.
     *
     * @param pageable pagination parameters
     * @return page of {@link Staff} entities
     */
    public Page<Staff> getAllStaff(Pageable pageable) {
        return staffRepository.findAll(pageable);
    }
}
