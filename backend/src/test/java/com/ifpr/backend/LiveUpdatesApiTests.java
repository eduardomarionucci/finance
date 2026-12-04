package com.ifpr.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:live-api;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.datasource.hikari.maximum-pool-size=2"
})
@AutoConfigureMockMvc
@DirtiesContext
class LiveUpdatesApiTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired HikariDataSource dataSource;

    @Test void openStreamReleasesDatabaseConnectionAndAllowsCommittedWrites() throws Exception {
        var registration = mvc.perform(post("/api/v1/auth/register").contentType("application/json")
            .content("{\"name\":\"Live test\",\"email\":\"live@example.com\",\"password\":\"TestPass123!\"}"))
            .andExpect(status().isCreated()).andReturn();
        var token = json.readTree(registration.getResponse().getContentAsString()).get("token").asText();
        var stream = mvc.perform(get("/api/v1/events").header("Authorization", "Bearer " + token))
            .andExpect(request().asyncStarted()).andReturn();
        assertEquals(0, dataSource.getHikariPoolMXBean().getActiveConnections());
        var wallet = mvc.perform(post("/api/v1/wallets").header("Authorization", "Bearer " + token)
            .contentType("application/json").content("{\"name\":\"Teste\"}"))
            .andExpect(status().isCreated()).andReturn();
        var id = json.readTree(wallet.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(get("/api/v1/wallets/" + id).header("Authorization", "Bearer " + token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Teste"));
        assertEquals(2, stream.getResponse().getContentAsString().split("event:changed", -1).length - 1);
        assertEquals(0, dataSource.getHikariPoolMXBean().getActiveConnections());
    }
}
