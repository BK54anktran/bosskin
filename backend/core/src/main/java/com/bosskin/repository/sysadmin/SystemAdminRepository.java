package com.bosskin.repository.sysadmin;

import com.bosskin.entity.sysadmin.SystemAdmin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SystemAdminRepository extends JpaRepository<SystemAdmin, Long> {
    Optional<SystemAdmin> findByEmail(String email);
    boolean existsByEmail(String email);
}
