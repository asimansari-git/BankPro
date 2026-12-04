package com.asimansari.bankpro;

import com.asimansari.bankpro.account.Account;
import com.asimansari.bankpro.account.AccountRepository;
import com.asimansari.bankpro.account.AccountType;
import com.asimansari.bankpro.account.Status;
import com.asimansari.bankpro.transaction.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "spring.mail.host=localhost",
        "spring.mail.port=1025",
        "spring.mail.username=test@bankpro.local",
        "spring.mail.password=testpass",
        "frontend.url=http://localhost:3000",
        "app.jwt.secret-key=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
        "app.admin.username=admin",
        "app.admin.password=TestAdminPassword123!"
})
@Testcontainers(disabledWithoutDocker = true)
class BankProPostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionService transactionService;

    @Test
    void flywayMigrationsAndJpaValidate_SucceedOnPostgres() {
        assertTrue(postgres.isRunning());
        assertNotNull(accountRepository.count());
    }

    @Test
    void concurrentWithdrawals_PreventOverdraftUnderPessimisticLock() throws Exception {
        Account account = new Account();
        account.setBalance(new BigDecimal("600.0000"));
        account.setStatus(Status.ACTIVE);
        account.setType(AccountType.SAVING);
        Account saved = accountRepository.save(account);
        Long accountNumber = saved.getAccountNumber();

        int threadCount = 10;
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < threadCount; i++) {
                Callable<Boolean> task = () -> {
                    ready.countDown();
                    start.await();
                    try {
                        transactionService.staffWithdraw(accountNumber, new BigDecimal("100.00"));
                        return true;
                    } catch (IllegalArgumentException ex) {
                        return false;
                    }
                };
                futures.add(executor.submit(task));
            }
            ready.await();
            start.countDown();

            int successes = 0;
            int failures = 0;
            for (Future<Boolean> future : futures) {
                try {
                    if (future.get()) {
                        successes++;
                    } else {
                        failures++;
                    }
                } catch (ExecutionException ex) {
                    throw new AssertionError("Unexpected exception during concurrent withdrawal", ex.getCause());
                }
            }

            assertEquals(5, successes);
            assertEquals(5, failures);
        }

        Account reloaded = accountRepository.findById(accountNumber).orElseThrow();
        assertEquals(0, new BigDecimal("100.0000").compareTo(reloaded.getBalance()));
    }
}
