package com.project.expensepilot.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.project.expensepilot.model.Expense;
import com.project.expensepilot.model.IdempotencyRecord;
import com.project.expensepilot.model.UserEntity;
import com.project.expensepilot.repo.ExpenseRepo;
import com.project.expensepilot.repo.IdempotencyRepo;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class IdempotentExpenseService {
    private final ExpenseWriter writer;
    private final ExpenseRepo expenseRepo;
    private final IdempotencyRepo idempotencyRepo;

    public Expense create(UserEntity user, String key, Expense expense) {
        if (key.isBlank() || key.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key must be 1-100 characters");
        }
        String hash = hash(expense);

        Optional<IdempotencyRecord> earlier = idempotencyRepo.findByUserIdAndIdempotencyKey(user.getId(), key);
        if (earlier.isPresent()) return replay(earlier.get(), hash);

        try {
            return writer.createOnce(user, key, hash, expense);
        } catch (DataIntegrityViolationException e) {
            // Another request with the same key won the race. If not, it is a real error.
            IdempotencyRecord winner = idempotencyRepo
                    .findByUserIdAndIdempotencyKey(user.getId(), key).orElseThrow(() -> e);
            return replay(winner, hash);
        }
    }

    private Expense replay(IdempotencyRecord record, String hash) {
        if (!record.getRequestHash().equals(hash)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "This Idempotency-Key was already used with different data");
        }
        return expenseRepo.findById(record.getExpenseId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.GONE, "That expense was deleted"));
    }

    private String hash(Expense e) {
        String data = e.getAmount() + "|" + e.getType() + "|" + e.getCategory() + "|"
                + e.getDescription() + "|" + e.getDate();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}