package com.screenprog.application.controller;

import com.screenprog.application.dtos.StaffDepositWithdrawDTO;
import com.screenprog.application.dtos.TransactionResponse;
import com.screenprog.application.dtos.TransferDTO;
import com.screenprog.application.for_optimization.TransactionDetails;
import com.screenprog.application.model.*;
import com.screenprog.application.service.CentralizedService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;
import java.net.URI;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/staff")
public class StaffController {
    final private CentralizedService service;
    final private Logger LOGGER = LoggerFactory.getLogger(StaffController.class);

    public StaffController(CentralizedService service) {
        this.service = service;
    }

    @GetMapping("all-transactions")
    public ResponseEntity<Page<TransactionResponse>> allTransactions(@PageableDefault(size = 20) Pageable pageable){
        return ResponseEntity.ok(service.getAllTransactions(pageable).map(TransactionResponse::from));
    }


    @PostMapping("deposit")
    public ResponseEntity<String> deposit(@RequestBody @Valid StaffDepositWithdrawDTO dto){
        Transaction transaction = service.deposit(dto.accountNumber(), dto.amount());
        if(transaction == null)
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok("Deposit Successful");
    }


    @PutMapping("withdraw")
    public ResponseEntity<String> withdraw(@RequestBody @Valid StaffDepositWithdrawDTO dto){
        LOGGER.info("Inside withdraw");
        Transaction transaction = service.withdraw(dto.accountNumber(), dto.amount());
        if (transaction == null)
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok("Withdrawal Successful");
    }

    /*TODO: Add a feature to fetch the pending accounts to make them active*/


    /*TODO: Test this end point :o DONE*/
    /*TODO: The precision needs to be fixed from 7876.540000000001 to 7876.54*/
    @PutMapping("transfer-amount")
    public ResponseEntity<TransactionResponse> transferAmount(@RequestBody @Valid TransferDTO transferDTO){
        return ResponseEntity.ok(TransactionResponse.from(service.transferAmount(transferDTO)));
    }



}
