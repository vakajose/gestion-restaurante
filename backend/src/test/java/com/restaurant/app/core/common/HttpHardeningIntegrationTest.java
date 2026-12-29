package com.restaurant.app.core.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class HttpHardeningIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Value("${app.storage.local-path:./uploads/dishes/}")
    private String localPath;

    private MockMvc mockMvc;
    private Path envFile;
    private Path validImageFile;
    private Path validCustomerImageFile;
    private Path customerEnvFile;

    @BeforeEach
    void setUp() throws IOException {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Path dishesDir = Paths.get(localPath).toAbsolutePath().normalize();
        Files.createDirectories(dishesDir);

        this.envFile = dishesDir.resolve(".env");
        Files.writeString(this.envFile, "SECRET=test\n");

        this.validImageFile = dishesDir.resolve("dish_test_12345678.webp");
        Files.write(this.validImageFile, new byte[] { 'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P' });

        Path customersDir = (dishesDir.getParent() != null ? dishesDir.getParent().resolve("customers") : dishesDir.resolve("customers")).normalize();
        Files.createDirectories(customersDir);
        this.customerEnvFile = customersDir.resolve(".env");
        Files.writeString(this.customerEnvFile, "SECRET=test\n");
        this.validCustomerImageFile = customersDir.resolve("customer_test_12345678.webp");
        Files.write(this.validCustomerImageFile, new byte[] { 'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P' });
    }

    @AfterEach
    void tearDown() throws IOException {
        if (envFile != null) {
            Files.deleteIfExists(envFile);
        }
        if (validImageFile != null) {
            Files.deleteIfExists(validImageFile);
        }
        if (customerEnvFile != null) {
            Files.deleteIfExists(customerEnvFile);
        }
        if (validCustomerImageFile != null) {
            Files.deleteIfExists(validCustomerImageFile);
        }
    }

    @Test
    void shouldRejectUploadsDotEnvWith401() throws Exception {
        mockMvc.perform(get("/uploads/.env"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectRootDotEnvWith401() throws Exception {
        mockMvc.perform(get("/.env"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectDishesDotEnvEvenWhenPresentOnDiskWith404ProblemDetail() throws Exception {
        mockMvc.perform(get("/uploads/dishes/.env"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.title").value("Recurso no encontrado"))
            .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void shouldReturn404ProblemDetailForNonExistentDishImage() throws Exception {
        mockMvc.perform(get("/uploads/dishes/inexistente.webp"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.title").value("Recurso no encontrado"))
            .andExpect(jsonPath("$.type").value("https://restaurant.com/errors/not-found"))
            .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void shouldServeValidDishImageWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/uploads/dishes/dish_test_12345678.webp"))
            .andExpect(status().isOk());
    }

    @Test
    void shouldRejectUnauthenticatedPostToDishImageWith401() throws Exception {
        mockMvc.perform(post("/uploads/dishes/dish_test_12345678.webp"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldServeValidCustomerPhotoWithoutAuthAndBlockDotEnv() throws Exception {
        mockMvc.perform(get("/uploads/customers/customer_test_12345678.webp"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/uploads/customers/.env"))
            .andExpect(status().isNotFound());
    }
}
