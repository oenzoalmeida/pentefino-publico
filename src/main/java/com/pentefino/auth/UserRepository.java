package com.pentefino.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface UserRepository extends JpaRepository<UserAccount, UUID> {
    Optional<UserAccount> findByEmailNormalized(String emailNormalized);
    long countByRoleAndStatus(UserAccount.Role role, UserAccount.Status status);
}
