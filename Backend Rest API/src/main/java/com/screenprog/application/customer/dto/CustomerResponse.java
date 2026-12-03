package com.screenprog.application.customer.dto;

import com.screenprog.application.account.dto.AccountResponse;
import com.screenprog.application.customer.Customer;

import java.time.LocalDate;
import java.util.List;

public record CustomerResponse(
        Long customerId,
        String firstName,
        String lastName,
        String email,
        String phoneNumber,
        String address,
        LocalDate dob,
        List<AccountResponse> accounts
) {
    public static CustomerResponse from(Customer customer) {
        if (customer == null) return null;
        List<AccountResponse> accountResponses = customer.getAccount() == null
                ? List.of()
                : customer.getAccount().stream().map(AccountResponse::from).toList();
        return new CustomerResponse(
                customer.getCustomerID(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getEmail(),
                customer.getPhoneNumber(),
                customer.getAddress(),
                customer.getDob(),
                accountResponses
        );
    }
}
