package com.ifpr.backend.controller;

import java.time.LocalDate;
import com.ifpr.backend.service.SummaryService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class SummaryController {
    private final SummaryService service;
    public SummaryController(SummaryService service) { this.service = service; }
    @GetMapping({"/summary", "/wallets/{walletId}/summary"})
    public SummaryService.Summary summary(@PathVariable(required = false) Long walletId,
            @RequestParam(required = false) LocalDate startDate, @RequestParam(required = false) LocalDate endDate,
            @RequestParam(required = false) Boolean completed) {
        return service.summary(walletId, startDate, endDate, completed);
    }
}
