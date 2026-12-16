package com.pentefino.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ForcedPasswordChangeFlowIT {
    @Autowired MockMvc mockMvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;

    private UserAccount seedMustChangeAdmin() {
        var user = UserAccount.provisioned("central.fixture@example.com",
                encoder.encode("TempFixture123"), UserAccount.Role.ADMIN);
        user.requirePasswordChange();
        return users.saveAndFlush(user);
    }

    @Test
    void mustChangeUserIsBlockedUntilPasswordChangeAndSessionsRotate() throws Exception {
        var seeded = seedMustChangeAdmin();

        var login = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"central.fixture@example.com\",\"password\":\"TempFixture123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andReturn();
        var session = login.getResponse().getCookie("SESSION");
        assertThat(session).isNotNull();

        // Guardas: qualquer endpoint da API responde 403 MUST_CHANGE_PASSWORD até a troca.
        mockMvc.perform(get("/api/v1/admin/overview").cookie(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("MUST_CHANGE_PASSWORD"));

        // Caminhos isentos continuam acessíveis.
        mockMvc.perform(get("/api/v1/auth/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        // Troca exige a senha atual correta.
        mockMvc.perform(post("/api/v1/auth/password/change").with(csrf()).cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"errada12345\",\"newPassword\":\"NovaSenhaForte123\",\"passwordConfirmation\":\"NovaSenhaForte123\"}"))
                .andExpect(status().is4xxClientError());

        // Troca válida limpa a flag e invalida a sessão corrente.
        mockMvc.perform(post("/api/v1/auth/password/change").with(csrf()).cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"TempFixture123\",\"newPassword\":\"NovaSenhaForte123\",\"passwordConfirmation\":\"NovaSenhaForte123\"}"))
                .andExpect(status().isNoContent());

        assertThat(users.findById(seeded.getId()).orElseThrow().isMustChangePassword()).isFalse();
        mockMvc.perform(get("/api/v1/auth/me").cookie(session))
                .andExpect(status().isUnauthorized());

        // Novo login com a senha definitiva acessa a API normalmente.
        var relogin = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"central.fixture@example.com\",\"password\":\"NovaSenhaForte123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andReturn();
        var fresh = relogin.getResponse().getCookie("SESSION");
        mockMvc.perform(get("/api/v1/admin/overview").cookie(fresh))
                .andExpect(status().isOk());
    }
}
