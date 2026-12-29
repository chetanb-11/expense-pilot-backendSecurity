package com.project.expensepilot;

import com.project.expensepilot.model.UserEntity;
import com.project.expensepilot.repo.*;
import com.project.expensepilot.security.JWTGenerator;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:idem;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never"})
class IdempotencyTests {
    @Autowired TestRestTemplate http;
    @Autowired UserRepo users;
    @Autowired ExpenseRepo expenses;
    @Autowired IdempotencyRepo records;
    @Autowired JWTGenerator jwt;
    String token;

    @BeforeEach
    void setUp() {
        records.deleteAll(); expenses.deleteAll(); users.deleteAll();
        token = newUser("chetan");
    }

    String newUser(String name) {
        UserEntity u = new UserEntity();
        u.setUsername(name); u.setPassword("x"); u.setEmail(name + "@test.com");
        users.save(u);
        return jwt.generateToken(new UsernamePasswordAuthenticationToken(name, null, List.of()));
    }

    ResponseEntity<String> post(String token, String key, double amount) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        if (key != null) h.set("Idempotency-Key", key);
        Map<String, Object> body = Map.of("amount", amount, "type", "Expense",
                "category", "Food", "description", "Lunch", "date", "2026-12-29");
        return http.postForEntity("/api/expense", new HttpEntity<>(body, h), String.class);
    }

    @Test
    void retryReturnsTheSameExpense() {
        ResponseEntity<String> first = post(token, "k1", 250);
        ResponseEntity<String> retry = post(token, "k1", 250);
        assertEquals(201, first.getStatusCode().value());
        assertEquals(first.getBody(), retry.getBody());
        assertEquals(1, expenses.count());
    }

    @Test
    void sameKeyWithDifferentDataIsRejected() {
        post(token, "k1", 250);
        assertEquals(422, post(token, "k1", 999).getStatusCode().value());
        assertEquals(1, expenses.count());
    }

    @Test
    void differentKeysAndDifferentUsersCreateSeparateExpenses() {
        post(token, "k1", 250);
        post(token, "k2", 250);
        post(newUser("other"), "k1", 250);
        assertEquals(3, expenses.count());
    }

    @Test
    void twentyRequestsAtOnceCreateOneExpense() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(20);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ResponseEntity<String>>> calls = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            calls.add(pool.submit(() -> { start.await(); return post(token, "race", 250); }));
        }
        start.countDown();
        Set<String> bodies = new HashSet<>();
        for (Future<ResponseEntity<String>> c : calls) {
            ResponseEntity<String> r = c.get(30, TimeUnit.SECONDS);
            assertEquals(201, r.getStatusCode().value(), r.getBody());
            bodies.add(r.getBody());
        }
        pool.shutdown();
        assertEquals(1, bodies.size());
        assertEquals(1, expenses.count());
    }

    @Test
    void requestsWithoutAKeyStillWork() {
        assertEquals(201, post(token, null, 250).getStatusCode().value());
        assertEquals(1, expenses.count());
    }
}