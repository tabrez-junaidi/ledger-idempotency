package com.example.ledger;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class PostingWriter {

    private final JdbcTemplate jdbc;

    public PostingWriter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Inserts the posting and both ledger lines in one transaction.
     * Throws DuplicateKeyException if another request with the same key got there first.
     */
    @Transactional
    public long insert(String key, String hash, PostingRequest req) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO postings (idempotency_key, request_hash, reference) VALUES (?, ?, ?)",
                    new String[] {"id"});
            ps.setString(1, key);
            ps.setString(2, hash);
            ps.setString(3, req.reference());
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        jdbc.update("INSERT INTO ledger_lines (posting_id, account, amount) VALUES (?, ?, ?)",
                id, req.debitAccount(), req.amountPaise());
        jdbc.update("INSERT INTO ledger_lines (posting_id, account, amount) VALUES (?, ?, ?)",
                id, req.creditAccount(), -req.amountPaise());
        return id;
    }

    public Optional<StoredPosting> findByKey(String key) {
        List<StoredPosting> rows = jdbc.query(
                "SELECT id, request_hash, reference FROM postings WHERE idempotency_key = ?",
                (rs, n) -> new StoredPosting(rs.getLong("id"), rs.getString("request_hash"), rs.getString("reference")),
                key);
        return rows.stream().findFirst();
    }

    public long balance(String account) {
        Long sum = jdbc.queryForObject(
                "SELECT COALESCE(SUM(amount), 0) FROM ledger_lines WHERE account = ?", Long.class, account);
        return sum == null ? 0 : sum;
    }

    public long countPostings() {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM postings", Long.class);
        return n == null ? 0 : n;
    }

    public record StoredPosting(long id, String requestHash, String reference) {}
}
