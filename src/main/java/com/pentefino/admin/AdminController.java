package com.pentefino.admin;

import com.pentefino.auth.CurrentUser;
import com.pentefino.auth.UserAccount;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {
    private final CurrentUser currentUser;
    private final AdminUserService adminUsers;

    public AdminController(CurrentUser currentUser, AdminUserService adminUsers) {
        this.currentUser = currentUser;
        this.adminUsers = adminUsers;
    }

    record Overview(String email, UserAccount.Role role, String serviceStatus) {}

    @GetMapping("/overview")
    Overview overview(Authentication authentication) {
        var user = currentUser.require(authentication);
        return new Overview(user.getEmail(), user.getRole(), "ok");
    }

    public record AdminUserView(UUID id, String email, UserAccount.Role role, UserAccount.Status status,
                                Instant emailVerifiedAt, Instant createdAt) {
        static AdminUserView of(UserAccount u) {
            return new AdminUserView(u.getId(), u.getEmail(), u.getRole(), u.getStatus(),
                    u.getEmailVerifiedAt(), u.getCreatedAt());
        }
    }

    public record UpdateUserStatusRequest(boolean active) {}

    @GetMapping("/users")
    List<AdminUserView> users() {
        return adminUsers.list().stream().map(AdminUserView::of).toList();
    }

    @PatchMapping("/users/{id}")
    AdminUserView updateUserStatus(@PathVariable UUID id, @RequestBody UpdateUserStatusRequest body,
                                   Authentication authentication) {
        var admin = currentUser.require(authentication);
        return AdminUserView.of(adminUsers.updateStatus(admin.getId(), id, body.active()));
    }
}
