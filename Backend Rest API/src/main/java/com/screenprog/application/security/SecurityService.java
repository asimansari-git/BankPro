package com.screenprog.application.security;

import com.screenprog.application.repo.AccountRepository;
import org.springframework.stereotype.Service;

@Service
public class SecurityService {
    private final AccountRepository accountRepository;

    public SecurityService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public boolean ownsAccount(String username, Long accountNumber) {
        Long customerId = parseCustomerId(username);
        return customerId != null && accountRepository.existsByAccountNumberAndCustomer_CustomerID(accountNumber, customerId);
    }

    public boolean ownsCustomerId(String username, Long customerId){
        Long authId = parseCustomerId(username);
        return authId != null && authId.equals(customerId);
    }

    public boolean ownsUsername(String authUsername, String sentUsername){
        return authUsername != null && authUsername.equals(sentUsername);
    }

    private Long parseCustomerId(String username) {
        if (username == null) return null;
        try {
            return Long.valueOf(username);
        } catch (NumberFormatException e) {
            return null;
        }
    }

}
