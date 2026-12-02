package com.ifpr.backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ifpr.backend.dto.PerfilDtos.*;
import com.ifpr.backend.service.PerfilService;

@RestController
@RequestMapping("/perfil")
public class PerfilController {
    
    private PerfilService service;

    public PerfilController(PerfilService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<Response>> findAll() {
        return ResponseEntity.status(HttpStatus.OK).body(service.findAll().stream().map(Response::from).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Response> findById(@PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.OK).body(Response.from(service.findById(id)));
    }

    @PostMapping
    public ResponseEntity<Response> insert(@jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody Request profile) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(profile, false));
    }

    @PutMapping
    public ResponseEntity<Response> update(@jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody Request profile) {
        return ResponseEntity.status(HttpStatus.OK).body(service.save(profile, true));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteById(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
        }
        
}
