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

    @GetMapping("/wallets/{id}")
    public WalletResponse wallet(@PathVariable Long id) { return service.wallet(id); }

    @PutMapping("/wallets/{id}")
    public WalletResponse updateWallet(@PathVariable Long id, @Valid @RequestBody WalletRequest request) { return service.updateWallet(id, request); }

    @DeleteMapping("/wallets/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWallet(@PathVariable Long id) { service.deleteWallet(id); }

    @GetMapping("/categories")
    public List<CategoryResponse> categories(@RequestParam(required = false) String type) {
        if (type == null || type.isBlank()) return service.categories();
        try {
            var filter = com.ifpr.backend.model.TipoTransacao.parse(type);
            return service.categories().stream().filter(c -> c.type() == filter).toList();
        } catch (IllegalArgumentException exception) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo inválido.");
        }
    }

    @PostMapping("/categories") @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse createCategory(@Valid @RequestBody CategoryRequest request) { return service.createCategory(request); }

    @PutMapping("/categories/{id}")
    public CategoryResponse updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) { return service.updateCategory(id, request); }

    @DeleteMapping("/categories/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable Long id) { service.deleteCategory(id); }

    @GetMapping("/transactions")
    public List<TransactionResponse> transactions() { return service.transactions(); }

    @PostMapping("/transactions") @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse create(@Valid @RequestBody TransactionRequest request) { return service.save(null, request); }

    @PutMapping("/transactions/{id}")
    public TransactionResponse update(@PathVariable Long id, @Valid @RequestBody TransactionRequest request) { return service.save(id, request); }

    @DeleteMapping("/transactions/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }
}
