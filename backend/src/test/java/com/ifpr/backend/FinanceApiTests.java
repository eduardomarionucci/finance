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
    @Test void exportsFilteredReportWithoutLeakingOtherWallets() throws Exception {
        var payload = new java.util.HashMap<String, Object>(transaction(false));
        payload.put("description", "=HYPERLINK(\"evil\")");
        create("/transactions", owner, payload);
        create("/transactions", owner, transaction(true));
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/reports/transactions.csv").param("completed", "false")
            .header("Authorization", "Bearer " + owner)).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("'=")))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Compras"))));
        mvc.perform(get("/api/v1/reports/transactions.csv").header("Authorization", "Bearer " + other))
            .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("HYPERLINK"))));
        mvc.perform(get("/api/v1/reports/transactions.csv").param("walletId", String.valueOf(wallet))
            .header("Authorization", "Bearer " + other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/events")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/reports/transactions.csv")).andExpect(status().isUnauthorized());
    }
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

    @Test void managesMembersAndRevokesAccess() throws Exception {
        var path = "/wallets/" + wallet + "/members";
        long id = create("/transactions", owner, transaction(true)).get("id").asLong();
        long userId = create(path, owner, Map.of("email", "other@test.local", "role", "VISUALIZADOR")).get("userId").asLong();
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/wallets/" + wallet + "/transactions").header("Authorization", "Bearer " + other))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].editable").value(false));
        mvc.perform(patch("/api/v1" + path + "/" + userId).header("Authorization", "Bearer " + owner)
            .contentType("application/json").content("{\"role\":\"EDITOR\"}")).andExpect(status().isOk());
        em.flush(); em.clear();
        mvc.perform(delete("/api/v1/transactions/" + id).header("Authorization", "Bearer " + other)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1" + path + "/" + userId).header("Authorization", "Bearer " + owner)).andExpect(status().isNoContent());
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/wallets/" + wallet + "/transactions").header("Authorization", "Bearer " + other)).andExpect(status().isNotFound());
    }

    @Test void paginatesFiltersAndAggregatesBeforePagination() throws Exception {
        create("/transactions", owner, transaction(true));
        create("/transactions", owner, transaction(true));
        create("/transactions", owner, transaction(false));
        em.flush(); em.clear();
        String path = "/api/v1/wallets/" + wallet + "/transactions";
        mvc.perform(get(path).param("size", "1").param("page", "1").param("type", "EXPENSE")
            .param("categoryId", String.valueOf(category)).param("startDate", "2026-11-12").param("endDate", "2026-11-12")
            .param("search", "COMPRAS").param("completed", "true").header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.expenses").value(246.90)).andExpect(jsonPath("$.income").value(0));
        mvc.perform(get(path).param("type", "INCOME").header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/transactions/page").header("Authorization", "Bearer " + other))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0)).andExpect(jsonPath("$.expenses").value(0));
        mvc.perform(get(path).param("page", "99").header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(0)).andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test void rejectsInvalidPaginationAndFilters() throws Exception {
        for (var param : Map.of("page", "-1", "size", "101", "sort", "wallet.owner.password,desc", "type", "INVALID", "startDate", "not-a-date").entrySet()) {
            mvc.perform(get("/api/v1/transactions/page").param(param.getKey(), param.getValue()).header("Authorization", "Bearer " + owner)).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/v1/transactions/page").param("startDate", "2026-11-20").param("endDate", "2026-11-01")
            .header("Authorization", "Bearer " + owner)).andExpect(status().isBadRequest());
    }

    @Test void managesMembersAndRevokesTransactionAccess() throws Exception {
        var path = "/wallets/" + wallet + "/members";
        long id = create("/transactions", owner, transaction(true)).get("id").asLong();
        long userId = create(path, owner, Map.of("email", "other@test.local", "role", "VISUALIZADOR")).get("userId").asLong();
        em.flush(); em.clear();
        mvc.perform(get("/api/v1" + path).header("Authorization", "Bearer " + other))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(delete("/api/v1/transactions/" + id).header("Authorization", "Bearer " + other)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1" + path + "/" + userId).header("Authorization", "Bearer " + owner)
            .contentType("application/json").content("{\"role\":\"EDITOR\"}")).andExpect(status().isOk());
        em.flush(); em.clear();
        mvc.perform(put("/api/v1/transactions/" + id).header("Authorization", "Bearer " + other)
            .contentType("application/json").content(json.writeValueAsString(transaction(false)))).andExpect(status().isOk());
        mvc.perform(delete("/api/v1" + path + "/" + userId).header("Authorization", "Bearer " + owner)).andExpect(status().isNoContent());
        em.flush(); em.clear();
        mvc.perform(get("/api/v1" + path).header("Authorization", "Bearer " + other)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/transactions").header("Authorization", "Bearer " + other)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void protectsMembershipAndOwner() throws Exception {
        String path = "/api/v1/wallets/" + wallet + "/members";
        long ownerId = users.findByEmail("owner@test.local").orElseThrow().getId();
        mvc.perform(post(path).header("Authorization", "Bearer " + other).contentType("application/json")
            .content("{\"email\":\"other@test.local\",\"role\":\"EDITOR\"}")).andExpect(status().isForbidden());
        mvc.perform(post(path).header("Authorization", "Bearer " + owner).contentType("application/json")
            .content("{\"email\":\"missing@test.local\",\"role\":\"EDITOR\"}")).andExpect(status().isNotFound());
        mvc.perform(post(path).header("Authorization", "Bearer " + owner).contentType("application/json")
            .content("{\"email\":\"other@test.local\",\"role\":\"DONO\"}")).andExpect(status().isUnprocessableEntity());
        create("/wallets/" + wallet + "/members", owner, Map.of("email", "other@test.local", "role", "EDITOR"));
        mvc.perform(post(path).header("Authorization", "Bearer " + owner).contentType("application/json")
            .content("{\"email\":\"other@test.local\",\"role\":\"EDITOR\"}")).andExpect(status().isConflict());
        mvc.perform(delete(path + "/" + ownerId).header("Authorization", "Bearer " + owner)).andExpect(status().isUnprocessableEntity());
        mvc.perform(patch(path + "/" + ownerId).header("Authorization", "Bearer " + owner).contentType("application/json")
            .content("{\"role\":\"EDITOR\"}")).andExpect(status().isUnprocessableEntity());
        mvc.perform(delete(path + "/" + ownerId).header("Authorization", "Bearer " + other)).andExpect(status().isForbidden());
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

    @Test void summarizesPendingAndCompletedWithOptionalFields() throws Exception {
        String path = "/wallets/" + wallet + "/transactions";
        long income = create(path, owner, Map.of("amount", 500, "type", "INCOME", "date", "2026-11-12")).get("id").asLong();
        create(path, owner, Map.of("amount", 100, "type", "EXPENSE", "date", "2026-11-12", "completed", false));
        create(path, owner, Map.of("amount", 20, "type", "EXPENSE", "date", "2026-10-12"));
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/wallets/" + wallet + "/summary").param("startDate", "2026-11-01").header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalIncome").value(500)).andExpect(jsonPath("$.totalExpense").value(100))
            .andExpect(jsonPath("$.balance").value(400)).andExpect(jsonPath("$.transactionCount").value(2))
            .andExpect(jsonPath("$.byMonth[0].month").value("2026-11")).andExpect(jsonPath("$.byMonth[0].expense").value(100))
            .andExpect(jsonPath("$.byCategory[0].categoryName").value("Sem categoria"));
        mvc.perform(get("/api/v1/summary").param("completed", "true").header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(480));
        mvc.perform(get("/api/v1/summary").header("Authorization", "Bearer " + other))
            .andExpect(status().isOk()).andExpect(jsonPath("$.transactionCount").value(0));
        mvc.perform(get("/api/v1/wallets/" + wallet + "/summary").header("Authorization", "Bearer " + other)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1" + path + "/" + income).header("Authorization", "Bearer " + owner)).andExpect(status().isOk());
        long another = create("/wallets", owner, Map.of("name", "Outra carteira")).get("id").asLong();
        mvc.perform(delete("/api/v1/wallets/" + another + "/transactions/" + income).header("Authorization", "Bearer " + owner)).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1" + path + "/" + income).header("Authorization", "Bearer " + owner).contentType("application/json")
            .content("{\"amount\":600,\"type\":\"INCOME\",\"date\":\"2026-11-12\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.amount").value(600));
        mvc.perform(delete("/api/v1" + path + "/" + income).header("Authorization", "Bearer " + owner)).andExpect(status().isNoContent());
    }

    @Test void categoriesStayIndividual() throws Exception {
        long id = create("/transactions", owner, transaction(true)).get("id").asLong();
        create("/wallets/" + wallet + "/members", owner, Map.of("email", "other@test.local", "role", "EDITOR"));
        em.flush(); em.clear();
        mvc.perform(get("/api/v1/categories").header("Authorization", "Bearer " + other)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/categories").param("type", "INCOME").header("Authorization", "Bearer " + owner)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/categories").param("type", "EXPENSE").header("Authorization", "Bearer " + owner)).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(put("/api/v1/transactions/" + id).header("Authorization", "Bearer " + other).contentType("application/json")
            .content(json.writeValueAsString(transaction(false)))).andExpect(status().isOk());
        mvc.perform(post("/api/v1/transactions").header("Authorization", "Bearer " + other).contentType("application/json")
            .content(json.writeValueAsString(transaction(false)))).andExpect(status().isForbidden());
    }

    @Test void profileAuthAndErrorsFollowContract() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.error").value("Unauthorized"));
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
            .content("{\"name\":\"Duplicado\",\"email\":\"owner@test.local\",\"password\":\"test-password-123\"}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("Conflict"));
        mvc.perform(put("/api/v1/users/me").header("Authorization", "Bearer " + owner).contentType("application/json")
            .content("{\"name\":\"Nome atualizado\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Nome atualizado"));
        mvc.perform(patch("/api/v1/users/me/password").header("Authorization", "Bearer " + owner).contentType("application/json")
            .content("{\"currentPassword\":\"wrong\",\"newPassword\":\"new-password-123\"}")).andExpect(status().isUnprocessableEntity());
        mvc.perform(patch("/api/v1/users/me/password").header("Authorization", "Bearer " + owner).contentType("application/json")
            .content("{\"currentPassword\":\"test-password-123\",\"newPassword\":\"new-password-123\"}")).andExpect(status().isOk());
        var login = mvc.perform(post("/api/v1/auth/login").contentType("application/json")
            .content("{\"email\":\"owner@test.local\",\"password\":\"new-password-123\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer")).andExpect(jsonPath("$.expiresIn").isNumber())
            .andReturn().getResponse().getContentAsString();
        var jwt = json.readTree(login).get("accessToken").asText();
        var claims = json.readTree(java.util.Base64.getUrlDecoder().decode(jwt.split("\\.")[1]));
        org.junit.jupiter.api.Assertions.assertEquals(users.findByEmail("owner@test.local").orElseThrow().getId().toString(), claims.get("sub").asText());
        org.junit.jupiter.api.Assertions.assertEquals("owner@test.local", claims.get("email").asText());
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
