package com.ifpr.backend.controller;

import java.util.List;
import com.ifpr.backend.service.WalletMemberService;
import com.ifpr.backend.dto.WalletMemberDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/wallets/{id}/members")
public class WalletMemberController {
    private final WalletMemberService service;
    public WalletMemberController(WalletMemberService service) { this.service = service; }
    @GetMapping public List<Member> list(@PathVariable Long id) { return service.list(id); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Member add(@PathVariable Long id, @Valid @RequestBody AddMember request) { return service.add(id, request); }
    @PatchMapping("/{userId}")
    public Member update(@PathVariable Long id, @PathVariable Long userId, @Valid @RequestBody ChangeRole request) { return service.update(id, userId, request); }
    @DeleteMapping("/{userId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id, @PathVariable Long userId) { service.remove(id, userId); }
}
