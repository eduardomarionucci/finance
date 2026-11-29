package com.ifpr.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifpr.backend.repository.PasswordResetTokenRepository;
import com.ifpr.backend.repository.UserRepository;
import com.ifpr.backend.service.PasswordResetService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordResetProfileTests {
    @Test void debugTokenIsOnlyExposedInDevAndNeverInProduction() throws Exception {
        for (String[] profiles : new String[][] { {}, {"dev"}, {"prod"}, {"dev", "prod"}, {"dev", "production"} }) {
            var env = new MockEnvironment();
            env.setActiveProfiles(profiles);
            var users = mock(UserRepository.class);
            when(users.findByEmail(anyString())).thenReturn(Optional.empty());
            var service = new PasswordResetService(mock(PasswordResetTokenRepository.class), users, new BCryptPasswordEncoder(), env, mock(com.ifpr.backend.service.PasswordResetMailService.class));
            var response = service.forgot("unknown@test.local");
            boolean onlyDev = profiles.length == 1 && profiles[0].equals("dev");
            assertEquals(onlyDev, response.debugToken() != null);
            assertEquals(onlyDev, new ObjectMapper().writeValueAsString(response).contains("debugToken"));
        }
    }
}
