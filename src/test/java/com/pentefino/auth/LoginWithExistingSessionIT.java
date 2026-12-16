package com.pentefino.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class LoginWithExistingSessionIT {
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;

    @Test
    void loginOfMustChangeUserOverRealHttp() throws Exception {
        var u = UserAccount.provisioned("session.fixture@example.com", encoder.encode("TempFixture123"), UserAccount.Role.ADMIN);
        u.requirePasswordChange();
        users.saveAndFlush(u);
        var client = HttpClient.newHttpClient();
        var health = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/health")).build(), HttpResponse.BodyHandlers.ofString());
        String token = health.headers().firstValue("X-XSRF-TOKEN").orElseThrow();
        var req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json").header("X-XSRF-TOKEN", token).header("Cookie", "XSRF-TOKEN=" + token)
                .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"session.fixture@example.com\",\"password\":\"TempFixture123\"}")).build();
        var r = client.send(req, HttpResponse.BodyHandlers.ofString());
        
        assertThat(r.statusCode()).isEqualTo(200);
        String sess = r.headers().allValues("Set-Cookie").stream().filter(c -> c.startsWith("SESSION=")).findFirst().orElseThrow().split(";")[0];
        // segundo login carregando a sessao ja autenticada (flag must_change ativa)
        var req2 = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json").header("X-XSRF-TOKEN", token).header("Cookie", "XSRF-TOKEN=" + token + "; " + sess)
                .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"session.fixture@example.com\",\"password\":\"TempFixture123\"}")).build();
        var r2 = client.send(req2, HttpResponse.BodyHandlers.ofString());
        assertThat(r2.statusCode()).isEqualTo(200);
        assertThat(r2.body()).contains("\"mustChangePassword\":true");
        // demais rotas da API seguem bloqueadas com a mesma sessão
        var blocked = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/documents")).header("Cookie", sess).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(blocked.statusCode()).isEqualTo(403);
        assertThat(blocked.body()).contains("MUST_CHANGE_PASSWORD");
    }
}
