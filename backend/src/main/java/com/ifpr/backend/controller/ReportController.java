package com.ifpr.backend.controller;

import com.ifpr.backend.service.FinanceService;
import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {
    private final FinanceService service;
    public ReportController(FinanceService service) { this.service = service; }

    public static String cell(Object value) {
        String text = value == null ? "" : value.toString();
        if (text.matches("(?s)^[\\s\\p{Z}]*[=+@\\-].*") || text.startsWith("\t") || text.startsWith("\r") || text.startsWith("\n")) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    @GetMapping(value = "/transactions.csv", produces = "text/csv")
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Long walletId,
            @RequestParam(required = false) String type, @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) LocalDate startDate, @RequestParam(required = false) LocalDate endDate,
            @RequestParam(required = false) Boolean completed, @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "date,desc") String sort) {
        var csv = new StringBuilder("\uFEFFData;Descrição;Tipo;Valor;Categoria;Carteira;Status\r\n");
        int page = 0;
        while (true) {
            var result = service.search(walletId, type, categoryId, startDate, endDate, completed, search, page, 100, sort);
            if (result.totalElements() > 10000) throw new org.springframework.web.server.ResponseStatusException(
                HttpStatus.UNPROCESSABLE_ENTITY, "Limite de 10.000 transações por extrato. Ajuste os filtros.");
            for (var t : result.content()) {
                csv.append(cell(t.date())).append(';').append(cell(t.description())).append(';').append(cell(t.type()))
                    .append(';').append(cell(t.amount().toPlainString().replace('.', ','))).append(';').append(cell(t.categoryName()))
                    .append(';').append(cell(t.walletName())).append(';').append(cell(t.completed() ? "Realizada" : "Pendente")).append("\r\n");
            }
            if (++page >= result.totalPages()) break;
        }
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=extrato.csv")
            .header(HttpHeaders.CACHE_CONTROL, "no-store").contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }
}
