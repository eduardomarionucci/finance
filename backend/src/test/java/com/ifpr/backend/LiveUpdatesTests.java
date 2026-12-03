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
