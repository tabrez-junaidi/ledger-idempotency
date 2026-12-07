package com.example.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PostingServiceTest {

    @Autowired PostingService service;
    @Autowired PostingWriter writer;

    private static PostingRequest req(String ref) {
        return new PostingRequest("cash", "sales", 11800, ref);
    }

    @Test
    void retryWithSameKeyPostsOnce() {
        String key = UUID.randomUUID().toString();
        long before = writer.countPostings();

        Posting first = service.post(key, req("INV-1001"));
        Posting second = service.post(key, req("INV-1001"));

        assertThat(first.replayed()).isFalse();
        assertThat(second.replayed()).isTrue();
        assertThat(second.id()).isEqualTo(first.id());
        assertThat(writer.countPostings()).isEqualTo(before + 1);
    }

    @Test
    void sameKeyDifferentBodyIsRejected() {
        String key = UUID.randomUUID().toString();
        service.post(key, req("INV-2001"));
        assertThatThrownBy(() -> service.post(key, req("INV-2002")))
                .isInstanceOf(KeyReusedException.class);
    }

    @Test
    void concurrentRetriesPostOnce() throws Exception {
        String key = UUID.randomUUID().toString();
        long before = writer.countPostings();
        var pool = Executors.newFixedThreadPool(8);
        var calls = new ArrayList<Callable<Posting>>();
        for (int i = 0; i < 8; i++) {
            calls.add(() -> service.post(key, req("INV-3001")));
        }
        var ids = pool.invokeAll(calls).stream().map(f -> {
            try {
                return f.get().id();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }).distinct().toList();
        pool.shutdown();

        assertThat(ids).hasSize(1);
        assertThat(writer.countPostings()).isEqualTo(before + 1);
    }

    @Test
    void entriesBalance() {
        service.post(UUID.randomUUID().toString(), new PostingRequest("bank", "gst-payable", 5000, "GST-1"));
        assertThat(writer.balance("bank") + writer.balance("gst-payable")).isZero();
    }
}
