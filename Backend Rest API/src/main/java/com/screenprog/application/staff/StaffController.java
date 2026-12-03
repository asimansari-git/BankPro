package com.screenprog.application.staff;

import com.screenprog.application.staff.dto.StaffCreateDTO;
import com.screenprog.application.staff.dto.StaffResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

/**
 * Exposes admin-only staff management endpoints under {@code /admin}.
 */
@RestController("staffFeatureController")
@RequestMapping("/admin")
public class StaffController {

    private static final Logger LOGGER = LoggerFactory.getLogger(StaffController.class);

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    @PostMapping("/add-one-staff")
    public ResponseEntity<String> addStaff(@RequestBody @Valid StaffCreateDTO staffDto, UriComponentsBuilder ucb) {
        Staff created = staffService.addStaff(staffDto.toStaff());
        URI locationOfStaff = ucb.path("admin/get-staff/{id}")
                .buildAndExpand(created.getStaffId().toString())
                .toUri();
        return ResponseEntity.created(locationOfStaff).body("Created successfully");
    }

    @GetMapping("/get-staff/{id}")
    public ResponseEntity<StaffResponse> getStaff(@PathVariable Long id) {
        Staff staff = staffService.getStaff(id);
        if (staff == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(StaffResponse.from(staff));
    }

    @GetMapping("/get-all-staff")
    public ResponseEntity<Page<StaffResponse>> getAllStaff(@PageableDefault(size = 20) Pageable pageable) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        LOGGER.info(authentication.getName());
        return ResponseEntity.ok(staffService.getAllStaff(pageable).map(StaffResponse::from));
    }
}
