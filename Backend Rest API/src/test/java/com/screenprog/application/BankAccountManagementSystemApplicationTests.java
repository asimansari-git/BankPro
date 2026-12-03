package com.screenprog.application;

import com.screenprog.application.account.AccountType;
import com.screenprog.application.account.Status;
import com.screenprog.application.account.dto.AccountDTO;
import com.screenprog.application.transaction.dto.TransferDTO;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BankAccountManagementSystemApplicationTests {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void accountDto_PreservesLeadingZeroPin_AndRejectsNegativeBalance() {
        AccountDTO valid = new AccountDTO(1L, new BigDecimal("0.00"), Status.ACTIVE, AccountType.SAVING, "0123");
        assertTrue(validator.validate(valid).isEmpty());

        AccountDTO negativeBalance = new AccountDTO(1L, new BigDecimal("-10.00"), Status.ACTIVE, AccountType.SAVING, "0123");
        assertFalse(validator.validate(negativeBalance).isEmpty());
    }

    @Test
    void transferDto_RejectsSelfTransfer_AndNullBalance() {
        assertThrows(IllegalArgumentException.class, () ->
                new TransferDTO(1L, 1L, new BigDecimal("50.00"), "1234"));

        TransferDTO nullBalance = new TransferDTO(1L, 2L, null, "1234");
        assertFalse(validator.validate(nullBalance).isEmpty());
    }
}
