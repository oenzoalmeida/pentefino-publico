package com.pentefino.auth;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.*;
import org.springframework.security.core.context.*;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Autowired;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService service; private final AuthenticationManager authenticationManager; private final CurrentUser currentUser;
    private final AccountRateLimitService accountRateLimit;
    public AuthController(AuthService service, AuthenticationManager authenticationManager, CurrentUser currentUser) {
        this(service, authenticationManager, currentUser, null);
    }
    @Autowired
    public AuthController(AuthService service, AuthenticationManager authenticationManager, CurrentUser currentUser,
                          AccountRateLimitService accountRateLimit) {
        this.service = service; this.authenticationManager = authenticationManager; this.currentUser = currentUser;
        this.accountRateLimit = accountRateLimit;
    }
    record Credentials(@Email @NotBlank String email, @Size(min=10,max=128) String password) {}
    record RegisterRequest(@Email @NotBlank String email, @Size(min=10,max=128) String password,
                           @Size(min=10,max=128) String passwordConfirmation) {}
    record EmailRequest(@Email @NotBlank String email) {}
    record TokenRequest(@NotBlank String token) {}
    record ResetRequest(@NotBlank String token, @Size(min=10,max=128) String newPassword,
                        @Size(min=10,max=128) String passwordConfirmation) {}
    record UserView(String id, String email, boolean emailVerified, UserAccount.Role role, boolean mustChangePassword) { static UserView of(UserAccount u) { return new UserView(u.getId().toString(), u.getEmail(), u.getEmailVerifiedAt() != null, u.getRole(), u.isMustChangePassword()); } }
    record ChangePasswordRequest(@NotBlank String currentPassword, @Size(min=10,max=128) String newPassword,
                                 @Size(min=10,max=128) String passwordConfirmation) {}

    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody RegisterRequest body) {
        limit(body.email(), "register");
        if (!body.password().equals(body.passwordConfirmation())) {
            throw new IllegalArgumentException("As senhas não coincidem");
        }
        service.register(body.email(), body.password());
    }
    @PostMapping("/email-verification") void verify(@Valid @RequestBody TokenRequest body) { service.verify(body.token()); }
    @PostMapping("/email-verification/resend") @ResponseStatus(HttpStatus.ACCEPTED)
    void resend(@Valid @RequestBody EmailRequest body) { limit(body.email(), "resend"); service.resendVerification(body.email()); }
    @PostMapping("/password/forgot") @ResponseStatus(HttpStatus.ACCEPTED)
    void forgot(@Valid @RequestBody EmailRequest body) { limit(body.email(), "forgot"); service.forgotPassword(body.email()); }
    @PostMapping("/password/reset") @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset(@Valid @RequestBody ResetRequest body) {
        if (!body.newPassword().equals(body.passwordConfirmation())) {
            throw new IllegalArgumentException("As senhas não coincidem");
        }
        service.resetPassword(body.token(), body.newPassword());
    }

    @PostMapping("/login")
    UserView login(@Valid @RequestBody Credentials body, HttpServletRequest request, HttpServletResponse response) {
        limit(body.email(), "login");
        Authentication auth = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(UserAccount.normalize(body.email()), body.password()));
        var context = SecurityContextHolder.createEmptyContext(); context.setAuthentication(auth); SecurityContextHolder.setContext(context);
        // Rotate the identifier after credentials are verified, while retaining the
        // newly-created SecurityContext, so a pre-authentication id cannot be reused.
        request.getSession(true);
        request.changeSessionId();
        new HttpSessionSecurityContextRepository().saveContext(context, request, response);
        return UserView.of(currentUser.require(auth));
    }
    @PostMapping("/password/change") @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@Valid @RequestBody ChangePasswordRequest body, Authentication auth) {
        if (!body.newPassword().equals(body.passwordConfirmation())) {
            throw new IllegalArgumentException("As senhas não coincidem");
        }
        var user = currentUser.require(auth);
        limit(user.getEmail(), "change-password");
        service.changePasswordAuthenticated(user.getId(), body.currentPassword(), body.newPassword());
    }
    @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest request) { var session = request.getSession(false); if (session != null) session.invalidate(); SecurityContextHolder.clearContext(); }
    @GetMapping("/me") UserView me(Authentication auth) { return UserView.of(currentUser.require(auth)); }

    private void limit(String email, String operation) {
        if (accountRateLimit != null) {
            accountRateLimit.check(operation + "|" + UserAccount.normalize(email));
        }
    }
}
