package com.carebridge.repository;

import com.carebridge.model.CommunityHelper;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommunityHelperRepository extends JpaRepository<CommunityHelper, Long> {

    List<CommunityHelper> findByAvailabilityTrueOrderByRatingDesc();

    @Query("SELECT h FROM CommunityHelper h " +
           "WHERE (:skill IS NULL OR :skill = '' OR LOWER(h.skills) LIKE LOWER(CONCAT('%', :skill, '%'))) " +
           "AND (:location IS NULL OR :location = '' OR LOWER(h.location) LIKE LOWER(CONCAT('%', :location, '%'))) " +
           "ORDER BY h.availability DESC, h.rating DESC")
    List<CommunityHelper> searchHelpers(
            @Param("skill") String skill,
            @Param("location") String location
    );
}
