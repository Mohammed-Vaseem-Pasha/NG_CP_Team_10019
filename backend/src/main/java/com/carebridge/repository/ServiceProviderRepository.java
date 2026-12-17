package com.carebridge.repository;

import com.carebridge.model.ServiceProvider;
import com.carebridge.model.enums.ProviderAvailability;
import com.carebridge.model.enums.ProviderType;
import com.carebridge.model.enums.VerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ServiceProviderRepository extends JpaRepository<ServiceProvider, Long> {

    Optional<ServiceProvider> findByUserId(Long userId);

    List<ServiceProvider> findByProviderType(ProviderType providerType);

    List<ServiceProvider> findByAvailability(ProviderAvailability availability);

    List<ServiceProvider> findByVerificationStatus(VerificationStatus status);

    /**
     * Finds available (ONLINE) providers matching a service category substring (case-insensitive),
     * ordered by highest rating first.
     */
    @Query("SELECT p FROM ServiceProvider p " +
           "WHERE (:category IS NULL OR :category = '' OR LOWER(p.serviceCategory) LIKE LOWER(CONCAT('%', :category, '%'))) " +
           "AND (:onlyAvailable = false OR p.availability = com.carebridge.model.enums.ProviderAvailability.ONLINE) " +
           "ORDER BY p.rating DESC, p.experience DESC")
    List<ServiceProvider> searchProviders(
            @Param("category") String category,
            @Param("onlyAvailable") boolean onlyAvailable
    );
}
