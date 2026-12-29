package com.project.expensepilot.service;

import org.springframework.stereotype.Service;

import com.project.expensepilot.model.Expense;
import com.project.expensepilot.model.IdempotencyRecord;
import com.project.expensepilot.model.UserEntity;
import com.project.expensepilot.repo.ExpenseRepo;
import com.project.expensepilot.repo.IdempotencyRepo;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ExpenseWriter {
    private final ExpenseRepo expenseRepo;
    private final IdempotencyRepo idempotencyRepo;

    @Transactional
    public Expense createOnce(UserEntity user, String key, String hash, Expense expense){
        IdempotencyRecord record = idempotencyRepo.saveAndFlush(new IdempotencyRecord(user.getId(), key, hash));
        expense.setId(0);
        expense.setUser(user);
        Expense saved = expenseRepo.save(expense);
        record.setExpenseId(saved.getId());
        return saved;
    }
}
