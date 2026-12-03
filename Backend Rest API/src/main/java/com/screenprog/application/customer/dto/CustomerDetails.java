package com.screenprog.application.customer.dto;

import java.time.LocalDate;

public record CustomerDetails(Long customerID, String firstName, String lastName, LocalDate dob, String email) {
}
