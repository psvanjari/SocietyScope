package com.societyscope.analytics.repository;

import com.societyscope.analytics.entity.PriceRecord;
import com.societyscope.analytics.entity.PriceVerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PriceRecordRepository extends JpaRepository<PriceRecord, Long> {

    @EntityGraph(attributePaths = {"locality", "society", "dataSource"})
    Optional<PriceRecord> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"locality", "society", "dataSource"})
    Page<PriceRecord> findByVerificationStatus(PriceVerificationStatus verificationStatus, Pageable pageable);
}
