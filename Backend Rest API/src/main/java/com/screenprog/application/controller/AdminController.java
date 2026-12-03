package com.screenprog.application.controller;

import com.screenprog.application.dtos.StaffCreateDTO;
import com.screenprog.application.dtos.StaffResponse;
import com.screenprog.application.model.Staff;
import com.screenprog.application.service.CentralizedService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/admin")
public class AdminController {

    final private CentralizedService service;
    final private Logger LOGGER = LoggerFactory.getLogger(AdminController.class);
    public AdminController(CentralizedService service) {
        this.service = service;
    }

    /**
     * @param staff Staff object
     * @return String message 'Created successfully' */
    @PostMapping("/add-one-staff")
    public ResponseEntity<String> addStaff(@RequestBody @Valid StaffCreateDTO staffDto, UriComponentsBuilder ucb){
        Staff staff1 = service.addStaff(staffDto.toStaff());
        URI locationOfStaff = ucb.path("admin/get-staff/{id}")
                .buildAndExpand(staff1.getStaffId().toString())
                .toUri();
        return ResponseEntity.created(locationOfStaff).body("Created successfully");
    }

    @GetMapping("get-staff/{id}")
    public ResponseEntity<StaffResponse> getStaff(@PathVariable Long id){
        Staff staff = service.getStaff(id);
        if(staff == null)
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok(StaffResponse.from(staff));
    }

    @GetMapping("/get-all-staff")
    public ResponseEntity<Page<StaffResponse>> getAllStaff(@PageableDefault(size = 20) Pageable pageable){
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String name = authentication.getName();
        LOGGER.info(name);
        return ResponseEntity.ok(service.getAllStaff(pageable).map(StaffResponse::from));
    }


}
