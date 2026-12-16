package com.pentefino.admin;

import com.pentefino.auth.UserAccount;
import com.pentefino.auth.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminUserManagementIT {
    @Autowired MockMvc mockMvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;

    private UserAccount seed(String email, UserAccount.Role role) {
        return users.saveAndFlush(UserAccount.provisioned(email, encoder.encode("SenhaFixture123"), role));
    }

    private jakarta.servlet.http.Cookie login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        var session = result.getResponse().getCookie("SESSION");
        assertThat(session).isNotNull();
        return session;
    }

    @Test
    void listRequiresAdminRole() throws Exception {
        var admin = seed("admin-list@example.com", UserAccount.Role.ADMIN);
        var cliente = seed("cliente-list@example.com", UserAccount.Role.CLIENTE);

        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized());

        var clientSession = login("cliente-list@example.com", "SenhaFixture123");
        mockMvc.perform(get("/api/v1/admin/users").cookie(clientSession))
                .andExpect(status().isForbidden());

        var adminSession = login("admin-list@example.com", "SenhaFixture123");
        mockMvc.perform(get("/api/v1/admin/users").cookie(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email=='cliente-list@example.com')]").exists());
    }

    @Test
    void selfChangeIsRejected() throws Exception {
        var admin = seed("admin-self@example.com", UserAccount.Role.ADMIN);
        var adminSession = login("admin-self@example.com", "SenhaFixture123");

        mockMvc.perform(patch("/api/v1/admin/users/" + admin.getId()).with(csrf()).cookie(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertThat(users.findById(admin.getId()).orElseThrow().getStatus()).isEqualTo(UserAccount.Status.ACTIVE);
    }

    @Test
    void anotherActiveAdminCanBeDisabled() throws Exception {
        var admin = seed("admin-a@example.com", UserAccount.Role.ADMIN);
        var victim = seed("admin-b@example.com", UserAccount.Role.ADMIN);
        var session = login("admin-a@example.com", "SenhaFixture123");

        mockMvc.perform(patch("/api/v1/admin/users/" + victim.getId()).with(csrf()).cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));
        assertThat(users.findById(victim.getId()).orElseThrow().getStatus()).isEqualTo(UserAccount.Status.DISABLED);

        // Login do admin desativado passa a ser rejeitado.
        mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin-b@example.com\",\"password\":\"SenhaFixture123\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void pendingVerificationAccountCannotBeActivatedByToggle() throws Exception {
        var admin = seed("admin-pend@example.com", UserAccount.Role.ADMIN);
        var pending = users.saveAndFlush(UserAccount.pending("pendente-it@example.com", encoder.encode("SenhaFixture123")));
        var adminSession = login("admin-pend@example.com", "SenhaFixture123");

        // A barreira de verificação de e-mail não é contornável pelo toggle do admin.
        mockMvc.perform(patch("/api/v1/admin/users/" + pending.getId()).with(csrf()).cookie(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().is4xxClientError());
        assertThat(users.findById(pending.getId()).orElseThrow().getStatus())
                .isEqualTo(UserAccount.Status.PENDING_VERIFICATION);
    }

    @Test
    void disableCutsSessionsAndLoginImmediately() throws Exception {
        var admin = seed("admin-cut@example.com", UserAccount.Role.ADMIN);
        var cliente = seed("cliente-cut@example.com", UserAccount.Role.CLIENTE);
        var clientSession = login("cliente-cut@example.com", "SenhaFixture123");

        mockMvc.perform(get("/api/v1/auth/me").cookie(clientSession))
                .andExpect(status().isOk());

        var adminSession = login("admin-cut@example.com", "SenhaFixture123");
        mockMvc.perform(patch("/api/v1/admin/users/" + cliente.getId()).with(csrf()).cookie(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));

        // Sessão viva morre na hora.
        mockMvc.perform(get("/api/v1/auth/me").cookie(clientSession))
                .andExpect(status().isUnauthorized());
        // Novo login é rejeitado.
        mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cliente-cut@example.com\",\"password\":\"SenhaFixture123\"}"))
                .andExpect(status().is4xxClientError());

        // Reativação restaura o acesso.
        mockMvc.perform(patch("/api/v1/admin/users/" + cliente.getId()).with(csrf()).cookie(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        login("cliente-cut@example.com", "SenhaFixture123");
    }
}
