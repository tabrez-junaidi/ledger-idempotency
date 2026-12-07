package com.example.ledger;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class PostingController {

    private final PostingService service;
    private final PostingWriter writer;

    public PostingController(PostingService service, PostingWriter writer) {
        this.service = service;
        this.writer = writer;
    }

    @PostMapping("/postings")
    public ResponseEntity<Posting> create(@RequestHeader("Idempotency-Key") String key,
                                          @Valid @RequestBody PostingRequest req) {
        Posting p = service.post(key, req);
        return ResponseEntity.status(p.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .header("Idempotent-Replayed", String.valueOf(p.replayed()))
                .body(p);
    }

    @GetMapping("/accounts/{account}/balance")
    public Map<String, Object> balance(@PathVariable String account) {
        return Map.of("account", account, "balancePaise", writer.balance(account));
    }

    @ExceptionHandler(KeyReusedException.class)
    public ResponseEntity<Map<String, String>> keyReused(KeyReusedException e) {
        return ResponseEntity.unprocessableEntity().body(Map.of("error", e.getMessage()));
    }
}
