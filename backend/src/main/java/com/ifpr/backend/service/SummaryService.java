package com.ifpr.backend.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import com.ifpr.backend.dto.FinanceDtos.TransactionResponse;
import com.ifpr.backend.model.TipoTransacao;
import com.ifpr.backend.repository.TransacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
@Transactional(readOnly = true)
public class SummaryService {
    public record CategoryTotal(Long categoryId, String categoryName, TipoTransacao type, BigDecimal total, long transactionCount) {}
    public record MonthTotal(String month, BigDecimal income, BigDecimal expense) {}
    public record Summary(BigDecimal totalIncome, BigDecimal totalExpense, BigDecimal balance, long transactionCount,
        List<CategoryTotal> byCategory, List<MonthTotal> byMonth, List<TransactionResponse> recent) {}
    private final TransacaoRepository transactions;
    private final UserService users;
    private final FinanceService finance;
    public SummaryService(TransacaoRepository transactions, UserService users, FinanceService finance) {
        this.transactions = transactions; this.users = users; this.finance = finance;
    }
    public Summary summary(Long walletId, LocalDate startDate, LocalDate endDate, Boolean completed) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Período inválido.");
        if (walletId != null) finance.wallet(walletId);
        Long userId = users.getCurrentUser().getId();
        var totals = transactions.summaryTotals(userId, walletId, startDate, endDate, completed);
        var categories = transactions.summaryCategories(userId, walletId, startDate, endDate, completed).stream()
            .map(c -> new CategoryTotal(c.getCategoryId(), c.getCategoryName(), c.getType(), c.getTotal(), c.getTransactionCount())).toList();
        var months = transactions.summaryMonths(userId, walletId, startDate, endDate, completed).stream()
            .map(m -> new MonthTotal("%04d-%02d".formatted(m.getYearValue(), m.getMonthValue()), m.getIncome(), m.getExpense())).toList();
        var recent = finance.search(walletId, null, null, startDate, endDate, completed, "", 0, 5, "date,desc").content();
        return new Summary(totals.getIncome(), totals.getExpenses(), totals.getIncome().subtract(totals.getExpenses()),
            totals.getTransactionCount(), categories, months, recent);
    }
}
