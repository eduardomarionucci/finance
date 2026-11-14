package com.ifpr.backend.service;

import java.util.*;
import com.ifpr.backend.dto.FinanceDtos.*;
import com.ifpr.backend.exceptions.BusinessException;
import com.ifpr.backend.exceptions.ResourceNotFoundException;
import com.ifpr.backend.model.*;
import com.ifpr.backend.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class FinanceService {
    private final UserService users;
    private final WalletRepository wallets;
    private final CategoryRepository categories;
    private final TransacaoRepository transactions;

    public FinanceService(UserService users, WalletRepository wallets, CategoryRepository categories, TransacaoRepository transactions) {
        this.users = users;
        this.wallets = wallets;
        this.categories = categories;
        this.transactions = transactions;
    }

    private boolean canEdit(Wallet wallet, Long userId) {
        return wallet.getOwner().getId().equals(userId) || wallet.getMembers().stream().anyMatch(m ->
            m.getUser().getId().equals(userId) && (m.getRole() == PapelCarteira.EDITOR || m.getRole() == PapelCarteira.DONO));
    }

    private void requireEdit(Wallet wallet, Long userId) {
        if (!canEdit(wallet, userId)) throw new AccessDeniedException("Você não tem permissão para alterar esta carteira.");
    }

    @Transactional(readOnly = true)
    public List<WalletResponse> wallets() {
        Long userId = users.getCurrentUser().getId();
        return wallets.findAccessible(userId).stream().map(w -> new WalletResponse(w.getId(), w.getName(), canEdit(w, userId))).toList();
    }

    public WalletResponse createWallet(WalletRequest request) {
        Wallet wallet = new Wallet();
        wallet.setName(request.name().trim());
        wallet.setOwner(users.getCurrentUser());
        wallets.save(wallet);
        return new WalletResponse(wallet.getId(), wallet.getName(), true);
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> categories() {
        Long userId = users.getCurrentUser().getId();
        Map<Long, Category> visible = new LinkedHashMap<>();
        categories.findByUserIdOrderByName(userId).forEach(c -> visible.put(c.getId(), c));
        transactions.findAccessible(userId).stream().map(Transacao::getCategory).filter(Objects::nonNull)
            .forEach(c -> visible.put(c.getId(), c));
        return visible.values().stream().map(c -> new CategoryResponse(c.getId(), c.getName(), c.getType())).toList();
    }

    public CategoryResponse createCategory(CategoryRequest request) {
        User user = users.getCurrentUser();
        String name = request.name().trim();
        if (categories.existsByUserIdAndNameIgnoreCase(user.getId(), name))
            throw new BusinessException("Já existe uma categoria com este nome.");
        Category category = new Category();
        category.setUser(user);
        category.setName(name);
        category.setType(request.type());
        categories.save(category);
        return new CategoryResponse(category.getId(), category.getName(), category.getType());
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> transactions() {
        Long userId = users.getCurrentUser().getId();
        return transactions.findAccessible(userId).stream().map(t -> response(t, userId)).toList();
    }

    public TransactionResponse save(Long id, TransactionRequest request) {
        User user = users.getCurrentUser();
        Transacao transaction = id == null ? new Transacao() : find(id);
        if (id != null) requireEdit(transaction.getWallet(), user.getId());
        Wallet wallet = wallets.findById(request.walletId()).orElseThrow(() -> new ResourceNotFoundException("Carteira não encontrada."));
        requireEdit(wallet, user.getId());
        Category category = categories.findById(request.categoryId()).orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada."));
        boolean visibleCategory = categories().stream().anyMatch(c -> c.id().equals(category.getId()));
        if (!visibleCategory) throw new AccessDeniedException("Categoria indisponível para este usuário.");
        if (category.getType() != request.type()) throw new BusinessException("A categoria deve corresponder ao tipo da transação.");
        transaction.setWallet(wallet);
        transaction.setCategory(category);
        if (id == null) transaction.setCreatedBy(user);
        transaction.setDescription(request.description().trim());
        transaction.setAmount(request.amount());
        transaction.setType(request.type());
        transaction.setDate(request.date());
        transaction.setCompleted(request.completed());
        transactions.save(transaction);
        return response(transaction, user.getId());
    }

    public void delete(Long id) {
        Transacao transaction = find(id);
        requireEdit(transaction.getWallet(), users.getCurrentUser().getId());
        transactions.delete(transaction);
    }

    private Transacao find(Long id) {
        return transactions.findById(id).orElseThrow(() -> new ResourceNotFoundException("Transação não encontrada."));
    }

    private TransactionResponse response(Transacao t, Long userId) {
        return new TransactionResponse(t.getId(), t.getDescription(), t.getAmount(), t.getType(), t.getDate(),
            t.getWallet().getId(), t.getWallet().getName(), t.getCategory() == null ? null : t.getCategory().getId(),
            t.getCategory() == null ? "Sem categoria" : t.getCategory().getName(), t.isCompleted(), canEdit(t.getWallet(), userId));
    }
}
