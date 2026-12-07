package com.example.ledger;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class PostingService {

    private final PostingWriter writer;

    public PostingService(PostingWriter writer) {
        this.writer = writer;
    }

    /*
     * Not @Transactional on purpose. The insert runs in its own transaction in
     * PostingWriter; if it loses a race on the unique key, that transaction is
     * already rolled back and we can read the winner's row here.
     * Checking first and inserting second without the unique constraint is the
     * bug this whole repo is about: two retries arriving together both see
     * "no row" and both post.
     */
    public Posting post(String key, PostingRequest req) {
        String hash = sha256(req.canonical());

        var existing = writer.findByKey(key);
        if (existing.isPresent()) {
            return replay(key, hash, existing.get());
        }
        try {
            long id = writer.insert(key, hash, req);
            return new Posting(id, req.reference(), false);
        } catch (DuplicateKeyException race) {
            var winner = writer.findByKey(key).orElseThrow(() -> race);
            return replay(key, hash, winner);
        }
    }

    private Posting replay(String key, String hash, PostingWriter.StoredPosting stored) {
        if (!stored.requestHash().equals(hash)) {
            throw new KeyReusedException(key);
        }
        return new Posting(stored.id(), stored.reference(), false).asReplay();
    }

    static String sha256(String s) {
        try {
            var md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
