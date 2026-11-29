package com.ifpr.backend.controller;

import com.ifpr.backend.dto.PasswordResetDtos.*;
import com.ifpr.backend.dto.MessageResponse;
import com.ifpr.backend.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class PasswordResetController {
    private final PasswordResetService service;
    public PasswordResetController(PasswordResetService service) { this.service = service; }

    @PostMapping("/forgot-password")
    public ResponseEntity<ForgotResponse> forgot(@Valid @RequestBody ForgotRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.forgot(request.email()));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> reset(@Valid @RequestBody ResetRequest request) {
        service.reset(request.token(), request.newPassword());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new MessageResponse("Senha redefinida com sucesso."));
    }
}
