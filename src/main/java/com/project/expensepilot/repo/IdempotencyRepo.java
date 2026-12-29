package com.project.expensepilot.repo;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.project.expensepilot.model.IdempotencyRecord;

public interface  IdempotencyRepo extends JpaRepository<IdempotencyRecord, Long> {
    Optional<IdempotencyRecord> findByUserIdAndIdempotencyKey(int userId, String idempotencyKey);
}
