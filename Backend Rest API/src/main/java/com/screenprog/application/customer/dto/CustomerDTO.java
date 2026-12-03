package com.screenprog.application.customer.dto;

import com.screenprog.application.customer.Customer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CustomerDTO(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank String dob,
        @NotBlank String address,
        @NotBlank @Size(min = 8) String password,
        @NotBlank String phoneNumber,
        @NotBlank @Email String email,
        byte[] image) {
    /*This method  is converting the CustomerDTO object into Customer object
    * to save it into database*/
    public Customer toCustomer() {
        return new Customer(this.firstName, this.lastName, LocalDate.parse(this.dob), this.address, this.password, this.phoneNumber, this.email, image);
    }


}
