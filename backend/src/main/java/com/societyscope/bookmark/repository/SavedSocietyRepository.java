package com.societyscope.bookmark.repository;

import com.societyscope.bookmark.entity.SavedSociety;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SavedSocietyRepository extends JpaRepository<SavedSociety, Long> {

    boolean existsByUserIdAndSocietyId(Long userId, Long societyId);

    Optional<SavedSociety> findByUserIdAndSocietyId(Long userId, Long societyId);

    @EntityGraph(attributePaths = {"society", "society.locality"})
    Page<SavedSociety> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
}
