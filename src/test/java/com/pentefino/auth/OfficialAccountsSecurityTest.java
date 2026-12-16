package com.pentefino.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.bootstrap-users.enabled=true",
        "app.bootstrap-users.admin-email=official-admin@example.com",
        "app.bootstrap-users.admin-password=AdminSecret123!",
        "app.bootstrap-users.client-email=official-client@example.com",
        "app.bootstrap-users.client-password=ClientSecret123!"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OfficialAccountsSecurityTest {
    @Autowired MockMvc mockMvc;
    @Autowired UserRepository users;

    @Test
    void adminCanLoginAndAccessAdminEndpoint() throws Exception {
        var login = login("official-admin@example.com", "AdminSecret123!")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();

        var session = login.getResponse().getCookie("SESSION");
        assertThat(session).isNotNull();
        mockMvc.perform(get("/api/v1/admin/overview").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("official-admin@example.com"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void clientCanLoginButCannotAccessAdminEndpoint() throws Exception {
        var login = login("official-client@example.com", "ClientSecret123!")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CLIENTE"))
                .andReturn();

        var session = login.getResponse().getCookie("SESSION");
        assertThat(session).isNotNull();
        mockMvc.perform(get("/api/v1/admin/overview").cookie(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousVisitorCannotAccessAdminEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/admin/overview"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void bootstrapCreatesExactlyTheConfiguredOfficialIdentitiesWithHashedPasswords() {
        var admin = users.findByEmailNormalized("official-admin@example.com").orElseThrow();
        var client = users.findByEmailNormalized("official-client@example.com").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(UserAccount.Role.ADMIN);
        assertThat(client.getRole()).isEqualTo(UserAccount.Role.CLIENTE);
        assertThat(admin.getStatus()).isEqualTo(UserAccount.Status.ACTIVE);
        assertThat(client.getStatus()).isEqualTo(UserAccount.Status.ACTIVE);
        assertThat(admin.getPasswordHash()).doesNotContain("AdminSecret123!");
        assertThat(client.getPasswordHash()).doesNotContain("ClientSecret123!");
    }

    private org.springframework.test.web.servlet.ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }
}
