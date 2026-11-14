package com.ifpr.backend.controller;

import java.util.List;
import com.ifpr.backend.dto.FinanceDtos.*;
import com.ifpr.backend.service.FinanceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class FinanceController {
    private final FinanceService service;
    public FinanceController(FinanceService service) { this.service = service; }

    @GetMapping("/wallets")
    public List<WalletResponse> wallets() { return service.wallets(); }

    @PostMapping("/wallets") @ResponseStatus(HttpStatus.CREATED)
    public WalletResponse createWallet(@Valid @RequestBody WalletRequest request) { return service.createWallet(request); }

    @GetMapping("/categories")
    public List<CategoryResponse> categories() { return service.categories(); }

    @PostMapping("/categories") @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse createCategory(@Valid @RequestBody CategoryRequest request) { return service.createCategory(request); }

    @GetMapping("/transactions")
    public List<TransactionResponse> transactions() { return service.transactions(); }

    @PostMapping("/transactions") @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse create(@Valid @RequestBody TransactionRequest request) { return service.save(null, request); }

    @PutMapping("/transactions/{id}")
    public TransactionResponse update(@PathVariable Long id, @Valid @RequestBody TransactionRequest request) { return service.save(id, request); }

    @DeleteMapping("/transactions/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }
}
