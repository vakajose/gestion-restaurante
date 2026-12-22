package com.restaurant.app.core.common;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class PublicVersionControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();
    }

    @Test
    @DisplayName("GET /api/v1/public/version responde 200 sin autenticación exponiendo solo version y commit")
    void shouldReturnPublicVersionWithoutAuth() throws Exception {
        mockMvc.perform(get("/api/v1/public/version"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.version").isString())
            .andExpect(jsonPath("$.commit").isString())
            .andExpect(jsonPath("$.spring").doesNotExist())
            .andExpect(jsonPath("$.java").doesNotExist());
    }
}
