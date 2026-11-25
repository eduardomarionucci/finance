package com.ifpr.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifpr.backend.model.*;
import com.ifpr.backend.repository.UserRepository;
import com.ifpr.backend.repository.WalletRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:finance;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureMockMvc
@Transactional
class FinanceApiTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EntityManager em;
    @Autowired UserRepository users;
    @Autowired WalletRepository wallets;
    String owner;
    String other;
    long wallet;
    long category;

    @BeforeEach void setup() throws Exception {
        owner = register("owner@test.local");
        other = register("other@test.local");
        wallet = create("/wallets", owner, Map.of("name", "Pessoal")).get("id").asLong();
        category = create("/categories", owner, Map.of("name", "Mercado", "type", "DESPESA")).get("id").asLong();
    }

    String register(String email) throws Exception {
        return json.readTree(mvc.perform(post("/api/v1/auth/register").contentType("application/json")
            .content(json.writeValueAsString(Map.of("name", "Finance Test", "email", email, "password", "test-password-123"))))
            .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString()).get("token").asText();
    }

    JsonNode create(String path, String token, Object body) throws Exception {
        return json.readTree(mvc.perform(post("/api/v1" + path).header("Authorization", "Bearer " + token)
            .contentType("application/json").content(json.writeValueAsString(body)))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    Map<String, Object> transaction(boolean completed) {
        return Map.of("description", "Compras", "amount", 123.45, "type", "DESPESA", "date", "2026-11-12",
            "walletId", wallet, "categoryId", category, "completed", completed);
    }

    @Test void persistsUpdatesAndDeletesTransactions() throws Exception {
        long id = create("/transactions", owner, transaction(false)).get("id").asLong();
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/transactions").header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].amount").value(123.45))
            .andExpect(jsonPath("$[0].completed").value(false));
        mvc.perform(put("/api/v1/transactions/" + id).header("Authorization", "Bearer " + owner)
            .contentType("application/json").content(json.writeValueAsString(transaction(true))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(true));
        mvc.perform(delete("/api/v1/transactions/" + id).header("Authorization", "Bearer " + owner)).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/transactions").header("Authorization", "Bearer " + owner)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void isolatesAccountsAndRejectsForeignResources() throws Exception {
        long id = create("/transactions", owner, transaction(true)).get("id").asLong();
        mvc.perform(get("/api/v1/transactions").header("Authorization", "Bearer " + other)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/categories").header("Authorization", "Bearer " + other)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/api/v1/transactions/" + id).header("Authorization", "Bearer " + other)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/transactions").header("Authorization", "Bearer " + other)
            .contentType("application/json").content(json.writeValueAsString(transaction(true)))).andExpect(status().isForbidden());
        wallet = create("/wallets", other, Map.of("name", "Outra")).get("id").asLong();
        mvc.perform(post("/api/v1/transactions").header("Authorization", "Bearer " + other)
            .contentType("application/json").content(json.writeValueAsString(transaction(true)))).andExpect(status().isForbidden());
    }

    @Test void enforcesViewerAndEditorRoles() throws Exception {
        long id = create("/transactions", owner, transaction(true)).get("id").asLong();
        WalletMember member = new WalletMember();
        member.setWallet(wallets.findById(wallet).orElseThrow());
        member.setUser(users.findByEmail("other@test.local").orElseThrow());
        member.setRole(PapelCarteira.VISUALIZADOR);
        em.persist(member); em.flush(); em.clear();
        mvc.perform(get("/api/v1/transactions").header("Authorization", "Bearer " + other))
            .andExpect(jsonPath("$[0].editable").value(false));
        mvc.perform(put("/api/v1/transactions/" + id).header("Authorization", "Bearer " + other)
            .contentType("application/json").content(json.writeValueAsString(transaction(false)))).andExpect(status().isForbidden());
        member = em.find(WalletMember.class, member.getId()); member.setRole(PapelCarteira.EDITOR);
        em.flush(); em.clear();
        mvc.perform(put("/api/v1/transactions/" + id).header("Authorization", "Bearer " + other)
            .contentType("application/json").content(json.writeValueAsString(transaction(false))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(false));
    }

    @Test void updatesAndDeletesUnusedCategories() throws Exception {
        mvc.perform(put("/api/v1/categories/" + category).header("Authorization", "Bearer " + owner)
            .contentType("application/json").content("{\"name\":\"Salário\",\"type\":\"RECEITA\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Salário"));
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/categories").header("Authorization", "Bearer " + owner))
            .andExpect(jsonPath("$[0].type").value("RECEITA"));
        mvc.perform(delete("/api/v1/categories/" + category).header("Authorization", "Bearer " + owner))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/categories").header("Authorization", "Bearer " + owner))
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test void protectsLinkedCategoriesAndRejectsDuplicateNames() throws Exception {
        create("/transactions", owner, transaction(true));
        mvc.perform(delete("/api/v1/categories/" + category).header("Authorization", "Bearer " + owner))
            .andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/api/v1/categories/" + category).header("Authorization", "Bearer " + owner)
            .contentType("application/json").content("{\"name\":\"Mercado\",\"type\":\"RECEITA\"}"))
            .andExpect(status().isUnprocessableEntity());
        create("/categories", owner, Map.of("name", "Lazer", "type", "DESPESA"));
        mvc.perform(put("/api/v1/categories/" + category).header("Authorization", "Bearer " + owner)
            .contentType("application/json").content("{\"name\":\" lazer \",\"type\":\"DESPESA\"}"))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test void walletCrudCascadesTransactionsAndMembersButKeepsCategories() throws Exception {
        create("/transactions", owner, transaction(true));
        WalletMember member = new WalletMember();
        member.setWallet(wallets.findById(wallet).orElseThrow());
        member.setUser(users.findByEmail("other@test.local").orElseThrow());
        member.setRole(PapelCarteira.EDITOR);
        em.persist(member); em.flush(); em.clear();
        mvc.perform(put("/api/v1/wallets/" + wallet).header("Authorization", "Bearer " + owner)
            .contentType("application/json").content("{\"name\":\"Casa\",\"description\":\"Contas da casa\"}"))
            .andExpect(status().isOk());
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/wallets/" + wallet).header("Authorization", "Bearer " + other))
            .andExpect(status().isOk()).andExpect(jsonPath("$.description").value("Contas da casa"))
            .andExpect(jsonPath("$.owned").value(false));
        mvc.perform(put("/api/v1/wallets/" + wallet).header("Authorization", "Bearer " + other)
            .contentType("application/json").content("{\"name\":\"Não permitido\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/wallets/" + wallet).header("Authorization", "Bearer " + other))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/wallets/" + wallet).header("Authorization", "Bearer " + owner))
            .andExpect(status().isNoContent());
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/wallets/" + wallet).header("Authorization", "Bearer " + owner))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/transactions").header("Authorization", "Bearer " + owner))
            .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/categories").header("Authorization", "Bearer " + owner))
            .andExpect(jsonPath("$.length()").value(1));
        org.junit.jupiter.api.Assertions.assertNull(em.find(WalletMember.class, member.getId()));
    }

    @Test void rejectsForeignCatalogChangesAndInvalidNames() throws Exception {
        mvc.perform(put("/api/v1/categories/" + category).header("Authorization", "Bearer " + other)
            .contentType("application/json").content("{\"name\":\"Teste\",\"type\":\"DESPESA\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/categories/" + category).header("Authorization", "Bearer " + other))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/wallets/" + wallet).header("Authorization", "Bearer " + other))
            .andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/wallets/" + wallet).header("Authorization", "Bearer " + owner)
            .contentType("application/json").content("{\"name\":\"   \"}"))
            .andExpect(status().isBadRequest());
    }

    @Test void validatesMoneyCategoryTypeAndRequiredFields() throws Exception {
        var invalid = new java.util.HashMap<>(transaction(true));
        invalid.put("amount", -1);
        mvc.perform(post("/api/v1/transactions").header("Authorization", "Bearer " + owner)
            .contentType("application/json").content(json.writeValueAsString(invalid))).andExpect(status().isBadRequest());
        invalid.put("amount", 1.001);
        mvc.perform(post("/api/v1/transactions").header("Authorization", "Bearer " + owner)
            .contentType("application/json").content(json.writeValueAsString(invalid))).andExpect(status().isBadRequest());
        invalid.put("amount", 10); invalid.put("type", "RECEITA");
        mvc.perform(post("/api/v1/transactions").header("Authorization", "Bearer " + owner)
            .contentType("application/json").content(json.writeValueAsString(invalid))).andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/v1/transactions").header("Authorization", "Bearer " + owner)
            .contentType("application/json").content("{}")).andExpect(status().isBadRequest());
    }
}
