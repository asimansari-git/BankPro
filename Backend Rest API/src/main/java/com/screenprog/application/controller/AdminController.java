package com.screenprog.application.controller;

import com.screenprog.application.dtos.AdminRegisterDTO;
import com.screenprog.application.dtos.LoginRequest;
import com.screenprog.application.dtos.StaffCreateDTO;
import com.screenprog.application.dtos.StaffResponse;
import com.screenprog.application.model.Staff;
import com.screenprog.application.model.Users;
import com.screenprog.application.model.Verified;
import com.screenprog.application.security.RateLimiterService;
import com.screenprog.application.service.CentralizedService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
/**
 * Controller for admin, this controller is only accessible by admin.
 * Login is accessible by everyone
 * @since November, 2024
 * @author Asim Ansari
 * */

@RestController
@RequestMapping("/admin")
public class AdminController {

    final private CentralizedService service;
    final private RateLimiterService rateLimiterService;
    final private Logger LOGGER = LoggerFactory.getLogger(AdminController.class);
    public AdminController(CentralizedService service, RateLimiterService rateLimiterService) {
        this.service = service;
        this.rateLimiterService = rateLimiterService;
    }

    /**
     * This method is accessible by everyone
     * It's purpose is to log in the user
     * @param loginRequest LoginRequest object, username and password
     * @return Verified object with token and path
     * */
    @PostMapping("login")
    public ResponseEntity<Verified> login(@RequestBody @Valid LoginRequest loginRequest){
        rateLimiterService.checkLimit("login:" + loginRequest.username(), 5, java.time.Duration.ofMinutes(15));
        Users user = Users.builder()
                .username(loginRequest.username())
                .password(loginRequest.password())
                .build();
        String token = service.verify(user);
        String path = null;
        if (token != null) {
            rateLimiterService.reset("login:" + loginRequest.username());
            path = service.getPath(user);
        }
        return ResponseEntity.ok(new Verified(token, path));
    }


    /**
     * This method is accessible by admin only
     * @param name Name of the user
     * @deprecated This method is not used anymore, It was intended for testing
     * */
    @Deprecated
    @GetMapping("/hello")
    public ResponseEntity<Map<String, String>> hello(@RequestParam String name){
        Map<String, String> map = new HashMap<>();
        String formatted = (name == null || name.isBlank())
                ? "Guest"
                : Character.toUpperCase(name.charAt(0)) + name.substring(1);

        map.put("msg", "Hello, " + formatted);
        LOGGER.info("in hello...");
        return ResponseEntity.ok(map);
    }

    /**
     * This method is accessible by admin only
     * @param adminRegisterDTO AdminRegisterDTO object with username, password and roles
     * @return String message
     * */
    @PostMapping("register")
    public ResponseEntity<String> adminRegister(@RequestBody @Valid AdminRegisterDTO adminRegisterDTO){
        LOGGER.info("Got into admin register");
        service.registerAdmin(adminRegisterDTO);
        return ResponseEntity.ok("Admin Created Successfully");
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
