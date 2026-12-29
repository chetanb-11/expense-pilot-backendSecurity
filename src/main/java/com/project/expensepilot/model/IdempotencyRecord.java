package com.project.expensepilot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity 
@Table (name="idempotency_record"
    , uniqueConstraints = @UniqueConstraint (columnNames = {"user_id", "idempotency_key"}))
@Getter @Setter @NoArgsConstructor 
public class IdempotencyRecord{
    @Id 
    @GeneratedValue (strategy = GenerationType.IDENTITY)
    private Long id;

    @Column (name = "user_id", nullable=false)
    private int userId;

    @Column (name="idempotency_key", nullable=false, length=100)
    private String idempotencyKey;
     @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "expense_id")
    private Integer expenseId;

    public IdempotencyRecord(int userId, String idempotencyKey, String requestHash) {
        this.userId = userId;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
    }
}