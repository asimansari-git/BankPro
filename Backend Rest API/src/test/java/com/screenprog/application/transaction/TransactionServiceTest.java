package com.screenprog.application.transaction;

import com.screenprog.application.account.Account;
import com.screenprog.application.account.AccountRepository;
import com.screenprog.application.account.AccountService;
import com.screenprog.application.account.DebitCard;
import com.screenprog.application.account.Status;
import com.screenprog.application.transaction.dto.TransferDTO;
import com.screenprog.application.transaction.dto.WithdrawDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionsRepository transactionsRepository;

    @Mock
    private AccountService accountService;

    @Spy
    private PasswordEncoder encoder = new BCryptPasswordEncoder(12);

    @InjectMocks
    private TransactionService transactionService;

    @Test
    void transferAmount_ShouldFail_WhenPinIncorrect_WithoutLocking() {
        Long senderId = 1L;
        Long receiverId = 2L;
        String encodedPin = encoder.encode("1234");

        when(accountRepository.findPinByAccountNumber(senderId)).thenReturn(Optional.of(encodedPin));

        TransferDTO transferDTO = new TransferDTO(senderId, receiverId, new BigDecimal("50.00"), "9999");

        String result = transactionService.transferAmount(transferDTO);

        assertEquals("Incorrect pin - Transaction failed!", result);
        verify(accountRepository, never()).findByAccountNumberWithLock(any());
        verify(transactionsRepository, never()).saveAll(any());
    }

    @Test
    void transferAmount_ShouldFail_WhenInsufficientBalance() {
        Long senderId = 1L;
        Long receiverId = 2L;
        String pin = "1234";
        String encodedPin = encoder.encode(pin);

        Account sender = new Account();
        sender.setAccountNumber(senderId);
        sender.setStatus(Status.ACTIVE);
        sender.setBalance(new BigDecimal("150.0000"));
        DebitCard senderCard = new DebitCard();
        senderCard.setPin(encodedPin);
        sender.setCard(senderCard);

        Account receiver = new Account();
        receiver.setAccountNumber(receiverId);
        receiver.setStatus(Status.ACTIVE);
        receiver.setBalance(new BigDecimal("100.0000"));

        when(accountRepository.findPinByAccountNumber(senderId)).thenReturn(Optional.of(encodedPin));
        when(accountRepository.findByAccountNumberWithLock(senderId)).thenReturn(Optional.of(sender));
        when(accountRepository.findByAccountNumberWithLock(receiverId)).thenReturn(Optional.of(receiver));

        TransferDTO transferDTO = new TransferDTO(senderId, receiverId, new BigDecimal("60.0000"), pin);

        String result = transactionService.transferAmount(transferDTO);

        assertEquals("Insufficient balance", result);
        verify(transactionsRepository, never()).saveAll(any());
    }

    @Test
    void transferAmount_ShouldSucceed_WhenBalanceSufficient() {
        Long senderId = 1L;
        Long receiverId = 2L;
        String pin = "1234";
        String encodedPin = encoder.encode(pin);

        Account sender = new Account();
        sender.setAccountNumber(senderId);
        sender.setStatus(Status.ACTIVE);
        sender.setBalance(new BigDecimal("500.0000"));
        DebitCard senderCard = new DebitCard();
        senderCard.setPin(encodedPin);
        sender.setCard(senderCard);

        Account receiver = new Account();
        receiver.setAccountNumber(receiverId);
        receiver.setStatus(Status.ACTIVE);
        receiver.setBalance(new BigDecimal("100.0000"));

        when(accountRepository.findPinByAccountNumber(senderId)).thenReturn(Optional.of(encodedPin));
        when(accountRepository.findByAccountNumberWithLock(senderId)).thenReturn(Optional.of(sender));
        when(accountRepository.findByAccountNumberWithLock(receiverId)).thenReturn(Optional.of(receiver));

        TransferDTO transferDTO = new TransferDTO(senderId, receiverId, new BigDecimal("100.0000"), pin);

        String result = transactionService.transferAmount(transferDTO);

        assertEquals("Transaction Successful", result);
        assertEquals(new BigDecimal("400.0000"), sender.getBalance());
        assertEquals(new BigDecimal("200.0000"), receiver.getBalance());
    }

    @Test
    void withdraw_ShouldFail_WhenPinIncorrect_WithoutLocking() {
        Long accountId = 1L;
        String encodedPin = encoder.encode("1234");
        when(accountRepository.findPinByAccountNumber(accountId)).thenReturn(Optional.of(encodedPin));

        WithdrawDTO dto = new WithdrawDTO(accountId, new BigDecimal("50.00"), "0000");

        assertThrows(IllegalArgumentException.class, () -> transactionService.withdraw(dto));
        verify(accountRepository, never()).findByAccountNumberWithLock(any());
    }
}
