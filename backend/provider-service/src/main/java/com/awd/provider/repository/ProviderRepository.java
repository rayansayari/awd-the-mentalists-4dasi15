package com.awd.provider.repository;

import java.util.List;
import com.awd.provider.enums.ProviderStatus;
import com.awd.provider.entity.Provider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProviderRepository extends JpaRepository<Provider, Long> {
    Optional<Provider> findByUserId(Long userId);

    List<Provider> findByStatusOrderByIdAsc(ProviderStatus status);
}
