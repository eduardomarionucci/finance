package com.ifpr.backend.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.ifpr.backend.model.Perfil;
import com.ifpr.backend.repository.PerfilRepository;

@Service
public class PerfilService {
    public com.ifpr.backend.dto.PerfilDtos.Response save(com.ifpr.backend.dto.PerfilDtos.Request request, boolean updating) {
        if (updating && request.id() == null) throw new com.ifpr.backend.exceptions.BusinessException("Informe o ID do perfil.");
        Perfil profile = updating ? findById(request.id()) : new Perfil();
        profile.setDescription(request.description().trim());
        return com.ifpr.backend.dto.PerfilDtos.Response.from(repository.save(profile));
    }
    
    @Autowired
    private PerfilRepository repository; 

    public Perfil insert(Perfil profile) {
        return repository.save(profile);
    }

    public Perfil update(Perfil profile) {
        Perfil foundedProfile = repository.findById(profile.getId())
            .orElseThrow(() -> new RuntimeException("Perfil não encontrado"));
            
        foundedProfile.setDescription(profile.getDescription());

        return repository.save(foundedProfile);
    }

    public void deleteById(Long id) {
        repository.deleteById(id);
    }

    public List<Perfil> findAll() {
        return repository.findAll();
    }

    public Perfil findById(Long id) {
        Perfil profile = repository.findById(id)
        .orElseThrow(() -> new com.ifpr.backend.exceptions.ResourceNotFoundException("Perfil não encontrado"));

        return profile;
    }
}
