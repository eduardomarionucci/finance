package com.ifpr.backend.controller;

import java.time.LocalDate;
import com.ifpr.backend.dto.FinanceDtos.TransactionPage;
import com.ifpr.backend.service.FinanceService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class TransactionSearchController {
    private final FinanceService service;
    public TransactionSearchController(FinanceService service) { this.service = service; }

    @GetMapping("/wallets/{walletId}/transactions/{id}")
    public com.ifpr.backend.dto.FinanceDtos.TransactionResponse detail(@PathVariable Long walletId, @PathVariable Long id) { return service.detail(walletId, id); }

    @PostMapping("/wallets/{walletId}/transactions")
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public com.ifpr.backend.dto.FinanceDtos.TransactionResponse create(@PathVariable Long walletId,
            @jakarta.validation.Valid @RequestBody com.ifpr.backend.dto.FinanceDtos.WalletTransactionRequest request) {
        return service.saveInWallet(walletId, null, request);
    }

    @PutMapping("/wallets/{walletId}/transactions/{id}")
    public com.ifpr.backend.dto.FinanceDtos.TransactionResponse update(@PathVariable Long walletId, @PathVariable Long id,
            @jakarta.validation.Valid @RequestBody com.ifpr.backend.dto.FinanceDtos.WalletTransactionRequest request) {
        return service.saveInWallet(walletId, id, request);
    }

    @DeleteMapping("/wallets/{walletId}/transactions/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long walletId, @PathVariable Long id) { service.deleteInWallet(walletId, id); }

    @GetMapping({"/transactions/page", "/wallets/{walletId}/transactions"})
    public TransactionPage search(@PathVariable(required = false) Long walletId,
            @RequestParam(name = "walletId", required = false) Long filterWalletId,
            @RequestParam(required = false) String type, @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) LocalDate startDate, @RequestParam(required = false) LocalDate endDate,
            @RequestParam(required = false) Boolean completed, @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "date,desc") String sort) {
        return service.search(walletId != null ? walletId : filterWalletId, type, categoryId, startDate, endDate,
            completed, search, page, size, sort);
    }
}
