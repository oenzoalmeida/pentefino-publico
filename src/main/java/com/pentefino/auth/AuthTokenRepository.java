package com.pentefino.auth;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface AuthTokenRepository extends JpaRepository<AuthToken, UUID> {
    Optional<AuthToken> findByTokenHash(String tokenHash);
    @Modifying
    @Query("delete from AuthToken t where t.userId = :userId and t.type = :type")
    void deleteForUserAndType(@Param("userId") UUID userId, @Param("type") AuthToken.Type type);
    @Modifying
    @Query("delete from AuthToken t where t.userId = :userId")
    void deleteByUserId(@Param("userId") UUID userId);
}
