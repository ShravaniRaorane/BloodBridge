package com.bloodbridge.dsa;

import com.bloodbridge.entity.BloodRequest;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;

public class RequestPriorityQueue {

    private static final Comparator<BloodRequest> PRIORITY = Comparator
            .comparingInt((BloodRequest request) -> urgencyRank(request.getUrgency())).reversed()
            .thenComparing(BloodRequest::getCreatedAt,
                    Comparator.nullsFirst(Comparator.naturalOrder()));

    private final PriorityQueue<BloodRequest> queue = new PriorityQueue<>(PRIORITY);

    public void add(BloodRequest request) {
        queue.add(request);
    }

    public BloodRequest poll() {
        return queue.poll();
    }

    public int size() {
        return queue.size();
    }

    public boolean isEmpty() {
        return queue.isEmpty();
    }

    public List<BloodRequest> orderedRequests() {
        PriorityQueue<BloodRequest> copy = new PriorityQueue<>(queue);
        ArrayList<BloodRequest> ordered = new ArrayList<>(copy.size());
        while (!copy.isEmpty()) {
            ordered.add(copy.poll());
        }
        return List.copyOf(ordered);
    }

    public static int urgencyRank(String urgency) {
        if (urgency == null) {
            return 0;
        }
        return switch (urgency.toLowerCase(Locale.ROOT)) {
            case "critical" -> 3;
            case "urgent" -> 2;
            case "normal" -> 1;
            default -> 0;
        };
    }
}
