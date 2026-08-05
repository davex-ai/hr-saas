package com.hrsaas.repository;

import com.hrsaas.entity.User;
import com.hrsaas.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {
    Optional<User> findByCompanyIdAndEmailIgnoreCase(UUID companyId, String email);
    Optional<User> findByIdAndCompanyId(UUID id, UUID companyId);
    Page<User> findByCompanyId(UUID companyId, Pageable pageable);
    boolean existsByCompanyIdAndEmailIgnoreCase(UUID companyId, String email);

    long countByCompanyIdAndDeletedAtIsNull(UUID companyId);
    long countByCompanyIdAndStatusAndDeletedAtIsNull(UUID companyId, UserStatus status);
}
