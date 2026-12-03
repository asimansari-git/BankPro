package com.screenprog.application.customer;

import com.screenprog.application.customer.dto.CustomerDTO;
import com.screenprog.application.customer.dto.CustomerDetails;
import com.screenprog.application.customer.dto.CustomerResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

/**
 * Exposes customer dashboard and staff customer-management endpoints
 * while preserving {@code /user/*} and {@code /staff/*} URL paths.
 */
@RestController
public class CustomerController {

    private static final Logger LOGGER = LoggerFactory.getLogger(CustomerController.class);

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PreAuthorize("@securityService.ownsCustomerId(authentication.name, #id)")
    @GetMapping("/user/dashboard")
    public ResponseEntity<CustomerResponse> dashboard(@RequestParam Long id) {
        LOGGER.info("We passed into dashboard endpoint");
        return customerService.getCustomerWithAccounts(id)
                .map(CustomerResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/staff/add-one-customer")
    public ResponseEntity<Void> addCustomer(@Valid @ModelAttribute CustomerDTO customer, UriComponentsBuilder ucb) {
        LOGGER.info("Inside add one customer");
        Customer created = customerService.addCustomer(customer);
        URI locationOfNewCustomer = ucb.path("/staff/get-customer/{id}")
                .buildAndExpand(created.getCustomerID())
                .toUri();
        return ResponseEntity.created(locationOfNewCustomer).build();
    }

    @GetMapping("/staff/get-customer")
    public ResponseEntity<CustomerResponse> getCustomer(@RequestParam Long id) {
        Customer customer = customerService.getCustomer(id);
        if (customer == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(CustomerResponse.from(customer));
    }

    @GetMapping("/staff/get-all-customers")
    public ResponseEntity<Page<CustomerDetails>> getAllCustomers(@PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(customerService.getAllCustomers(pageable));
    }
}
