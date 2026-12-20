package com.ticketing.appuser;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    boolean existsByLoginId(String loginId);
    java.util.Optional<AppUser> findByLoginId(String loginId);
}
