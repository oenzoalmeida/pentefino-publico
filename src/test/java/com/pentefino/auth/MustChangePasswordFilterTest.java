package com.pentefino.auth;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class MustChangePasswordFilterTest {

    private UserAccount adminRequiringChange() {
        var user = UserAccount.provisioned("central@example.com", "hash", UserAccount.Role.ADMIN);
        user.requirePasswordChange();
        return user;
    }

    private UsernamePasswordAuthenticationToken authFor(UserAccount user) {
        return new UsernamePasswordAuthenticationToken(user.getEmailNormalized(), null, AuthorityUtils.createAuthorityList("ROLE_" + user.getRole().name()));
    }

    @Test
    void blocksApiWhenPasswordChangeRequired() throws Exception {
        var currentUser = mock(CurrentUser.class);
        var user = adminRequiringChange();
        when(currentUser.require(any())).thenReturn(user);
        var filter = new MustChangePasswordFilter(currentUser);
        SecurityContextHolder.getContext().setAuthentication(authFor(user));
        var request = new MockHttpServletRequest("GET", "/api/v1/audits");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("MUST_CHANGE_PASSWORD");
        assertThat(chain.getRequest()).isNull();
        SecurityContextHolder.clearContext();
    }

    @Test
    void allowsExemptPaths() throws Exception {
        var currentUser = mock(CurrentUser.class);
        var user = adminRequiringChange();
        var filter = new MustChangePasswordFilter(currentUser);
        SecurityContextHolder.getContext().setAuthentication(authFor(user));
        for (String path : new String[]{"/api/v1/auth/me", "/api/v1/auth/logout", "/api/v1/auth/password/change"}) {
            var request = new MockHttpServletRequest("POST", path);
            var response = new MockHttpServletResponse();
            var chain = new MockFilterChain();
            filter.doFilter(request, response, chain);
            assertThat(chain.getRequest()).as(path).isNotNull();
        }
        SecurityContextHolder.clearContext();
    }

    @Test
    void passesThroughWhenNoChangeRequired() throws Exception {
        var currentUser = mock(CurrentUser.class);
        var user = UserAccount.provisioned("ok@example.com", "hash", UserAccount.Role.CLIENTE);
        when(currentUser.require(any())).thenReturn(user);
        var filter = new MustChangePasswordFilter(currentUser);
        SecurityContextHolder.getContext().setAuthentication(authFor(user));
        var request = new MockHttpServletRequest("GET", "/api/v1/audits");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        SecurityContextHolder.clearContext();
    }

    @Test
    void passesThroughAnonymous() throws Exception {
        var currentUser = mock(CurrentUser.class);
        var filter = new MustChangePasswordFilter(currentUser);
        var anon = new AnonymousAuthenticationToken("k", "anonymous", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        SecurityContextHolder.getContext().setAuthentication(anon);
        var request = new MockHttpServletRequest("GET", "/api/v1/auth/login");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        verifyNoInteractions(currentUser);
        SecurityContextHolder.clearContext();
    }
}
