package com.ifpr.backend.service;

import com.ifpr.backend.model.Wallet;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class LiveUpdates {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(LiveUpdates.class);
    private final Map<Long, Set<SseEmitter>> clients = new ConcurrentHashMap<>();

    public synchronized SseEmitter connect(Long userId) {
        var streams = clients.computeIfAbsent(userId, key -> ConcurrentHashMap.newKeySet());
        if (streams.size() >= 5) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "Limite de conexões simultâneas.");
        var emitter = new SseEmitter(45_000L);
        streams.add(emitter);
        Runnable cleanup = () -> remove(userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(() -> { cleanup.run(); emitter.complete(); });
        emitter.onError(error -> cleanup.run());
        send(userId, emitter);
        return emitter;
    }

    private synchronized void remove(Long userId, SseEmitter emitter) {
        var streams = clients.get(userId);
        if (streams != null) { streams.remove(emitter); if (streams.isEmpty()) clients.remove(userId); }
    }

    private void send(Long userId, SseEmitter emitter) {
        try { emitter.send(SseEmitter.event().name("changed").data("refresh")); }
        catch (IOException | RuntimeException error) {
            remove(userId, emitter);
            log.debug("Closing disconnected live update stream", error);
            try { emitter.complete(); } catch (RuntimeException ignored) { /* Already disconnected. */ }
        }
    }

    public void walletChanged(Wallet wallet) {
        Set<Long> recipients = new HashSet<>();
        recipients.add(wallet.getOwner().getId());
        wallet.getMembers().forEach(member -> recipients.add(member.getUser().getId()));
        afterCommit(recipients);
    }

    public void userChanged(Long id) { afterCommit(Set.of(id)); }

    private void afterCommit(Set<Long> recipients) {
        Runnable publish = () -> recipients.forEach(id -> {
            var streams = clients.get(id);
            if (streams != null) List.copyOf(streams).forEach(emitter -> send(id, emitter));
        });
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { publish.run(); }
            });
        } else publish.run();
    }
}
