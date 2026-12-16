package com.pentefino.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SpaHostingTest {
    @Autowired MockMvc mvc;

    @Test
    void servesCompiledFrontendAndDeepLinks() throws Exception {
        for (String path : new String[]{"/index.html", "/login", "/dashboard", "/auditoria/123",
                "/unknown/deep/client/route"}) {
            mvc.perform(get(path)).andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith("text/html"))
                    .andExpect(content().string(containsString("/assets/")));
        }
    }

    @Test
    void missingServerResourcesNeverReturnSpa() throws Exception {
        for (String path : new String[]{"/api", "/api/missing", "/actuator/missing",
                "/assets/missing", "/assets/missing.js", "/missing.css"}) {
            mvc.perform(get(path).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("test-user").roles("CLIENTE"))).andExpect(status().isNotFound())
                    .andExpect(content().string(not(containsString("<html"))));
        }
    }

    @Test
    void frontendDoesNotExposeAuthenticatedApi() throws Exception {
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"));
        mvc.perform(get("/actuator")).andExpect(status().isOk())
                .andExpect(jsonPath("$._links.health").exists());
    }
}
