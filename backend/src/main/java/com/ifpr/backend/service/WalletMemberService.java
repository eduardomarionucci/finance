package com.ifpr.backend.service;

import java.util.ArrayList;
import java.util.List;
import com.ifpr.backend.model.*;
import com.ifpr.backend.repository.*;
import com.ifpr.backend.exceptions.*;
import com.ifpr.backend.dto.WalletMemberDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.dao.DataIntegrityViolationException;

@Service
@Transactional
public class WalletMemberService {
    private final WalletRepository wallets;
    private final UserRepository users;
    private final UserService current;
    private final LiveUpdates updates;
    public WalletMemberService(WalletRepository wallets, UserRepository users, UserService current, LiveUpdates updates) {
        this.updates = updates;
        this.wallets = wallets; this.users = users; this.current = current;
    }
    private Wallet wallet(Long id, boolean ownerOnly) {
        var wallet = wallets.findById(id).orElseThrow(() -> new ResourceNotFoundException("Carteira não encontrada."));
        Long userId = current.getCurrentUser().getId();
        boolean owner = wallet.getOwner().getId().equals(userId);
        if (!owner && (ownerOnly || wallet.getMembers().stream().noneMatch(m -> m.getUser().getId().equals(userId))))
            throw new AccessDeniedException("Você não tem permissão para gerenciar ou consultar estes membros.");
        return wallet;
    }
    private void validateRole(PapelCarteira role) {
        if (role == PapelCarteira.DONO) throw new BusinessException("O dono da carteira não pode ser alterado por esta operação.");
    }
    private Member response(User user, PapelCarteira role) { return new Member(user.getId(), user.getName(), user.getEmail(), role); }
    @Transactional(readOnly = true)
    public List<Member> list(Long id) {
        var wallet = wallet(id, false);
        var result = new ArrayList<Member>();
        result.add(response(wallet.getOwner(), PapelCarteira.DONO));
        wallet.getMembers().stream().filter(m -> !m.getUser().getId().equals(wallet.getOwner().getId()))
            .forEach(m -> result.add(response(m.getUser(), m.getRole())));
        return result;
    }
    public Member add(Long id, AddMember request) {
        var wallet = wallet(id, true);
        validateRole(request.role());
        var user = users.findByEmail(request.email().trim()).orElseThrow(() -> new ResourceNotFoundException("E-mail não cadastrado."));
        if (wallet.getOwner().getId().equals(user.getId()) || wallet.getMembers().stream().anyMatch(m -> m.getUser().getId().equals(user.getId())))
            throw new DataIntegrityViolationException("Usuário já é membro da carteira.");
        var member = new WalletMember();
        member.setWallet(wallet); member.setUser(user); member.setRole(request.role());
        wallet.getMembers().add(member);
        wallets.saveAndFlush(wallet);
        updates.walletChanged(wallet);
        return response(user, request.role());
    }
    private WalletMember member(Wallet wallet, Long userId) {
        if (wallet.getOwner().getId().equals(userId)) throw new BusinessException("O dono não pode ser removido ou ter seu papel alterado.");
        return wallet.getMembers().stream().filter(m -> m.getUser().getId().equals(userId)).findFirst()
            .orElseThrow(() -> new ResourceNotFoundException("Membro não encontrado."));
    }
    public Member update(Long id, Long userId, ChangeRole request) {
        var wallet = wallet(id, true); validateRole(request.role());
        var member = member(wallet, userId); member.setRole(request.role());
        updates.walletChanged(wallet);
        return response(member.getUser(), member.getRole());
    }
    public void remove(Long id, Long userId) {
        var wallet = wallet(id, true);
        var member = member(wallet, userId);
        updates.walletChanged(wallet);
        wallet.getMembers().remove(member);
    }
}
