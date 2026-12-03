package com.ifpr.backend;

import com.ifpr.backend.controller.LiveUpdatesController;
import com.ifpr.backend.model.*;
import com.ifpr.backend.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class LiveUpdatesTests {
    @Test void disconnectedStreamDoesNotFailCommittedWrite() throws Exception {
        var updates = new LiveUpdates();
        var emitter = mock(org.springframework.web.servlet.mvc.method.annotation.SseEmitter.class);
        doThrow(new org.springframework.web.context.request.async.AsyncRequestNotUsableException("Disconnected"))
            .when(emitter).send(any(org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder.class));
        doThrow(new IllegalStateException("Already completed")).when(emitter).complete();
        var streams = java.util.concurrent.ConcurrentHashMap.<org.springframework.web.servlet.mvc.method.annotation.SseEmitter>newKeySet();
        streams.add(emitter);
        var clients = new java.util.concurrent.ConcurrentHashMap<Long, java.util.Set<org.springframework.web.servlet.mvc.method.annotation.SseEmitter>>();
        clients.put(1L, streams);
        org.springframework.test.util.ReflectionTestUtils.setField(updates, "clients", clients);
        TransactionSynchronizationManager.initSynchronization();
        try {
            updates.userChanged(1L);
            assertDoesNotThrow(() -> TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit()));
            assertTrue(clients.isEmpty());
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }

    @Test void deliversOnlyToRecipientsAfterCommit() throws Exception {
        var users = mock(UserService.class);
        var owner = new User(); owner.setId(1L);
        var other = new User(); other.setId(2L);
        var updates = new LiveUpdates();
        when(users.getCurrentUser()).thenReturn(owner);
        var mvc = MockMvcBuilders.standaloneSetup(new LiveUpdatesController(updates, users)).build();
        var connected = mvc.perform(get("/api/v1/events")).andReturn();
        assertTrue(connected.getRequest().isAsyncStarted());
        String initial = connected.getResponse().getContentAsString();
        assertTrue(initial.contains("event:changed"));
        updates.userChanged(other.getId());
        assertEquals(initial, connected.getResponse().getContentAsString());
        var wallet = new Wallet(); wallet.setOwner(owner);
        TransactionSynchronizationManager.initSynchronization();
        try {
            updates.walletChanged(wallet);
            assertEquals(initial, connected.getResponse().getContentAsString());
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
            assertEquals(initial + initial, connected.getResponse().getContentAsString());
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }

    @Test void limitsConnectionsPerUser() {
        var updates = new LiveUpdates();
        for (int i = 0; i < 5; i++) updates.connect(1L);
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> updates.connect(1L));
        assertDoesNotThrow(() -> updates.connect(2L));
    }
}
