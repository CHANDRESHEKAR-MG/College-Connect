package com.collegeconnect.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SupportTicketRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_SUBMISSIONS_PER_WINDOW = 3;
    private static final int MAX_TRACKED_CLIENTS = 4096;

    private final Map<String, ArrayDeque<Instant>> submissionsByClient = new HashMap<>();

    public synchronized void check(String clientAddress) {
        Instant now = Instant.now();
        Instant windowStart = now.minus(WINDOW);
        removeExpired(windowStart);

        String clientKey = clientAddress == null || clientAddress.isBlank()
                ? "unknown"
                : clientAddress;
        ArrayDeque<Instant> submissions = submissionsByClient.get(clientKey);
        if (submissions == null && submissionsByClient.size() >= MAX_TRACKED_CLIENTS) {
            throw tooManyRequests();
        }
        if (submissions == null) {
            submissions = new ArrayDeque<>();
            submissionsByClient.put(clientKey, submissions);
        }
        if (submissions.size() >= MAX_SUBMISSIONS_PER_WINDOW) {
            throw tooManyRequests();
        }
        submissions.addLast(now);
    }

    private void removeExpired(Instant windowStart) {
        Iterator<Map.Entry<String, ArrayDeque<Instant>>> iterator =
                submissionsByClient.entrySet().iterator();
        while (iterator.hasNext()) {
            ArrayDeque<Instant> submissions = iterator.next().getValue();
            while (!submissions.isEmpty() && submissions.peekFirst().isBefore(windowStart)) {
                submissions.removeFirst();
            }
            if (submissions.isEmpty()) {
                iterator.remove();
            }
        }
    }

    private ResponseStatusException tooManyRequests() {
        return new ResponseStatusException(
                HttpStatus.TOO_MANY_REQUESTS,
                "Too many support requests. Please try again later.");
    }
}
