package com.bloodbridge.service;

import com.bloodbridge.entity.BloodRequest;
import com.bloodbridge.dsa.RequestPriorityQueue;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RequestPriorityQueueTest {

    @Test
    void ordersByUrgencyThenOldestCreationTime() throws ReflectiveOperationException {
        BloodRequest normal = request("normal", Instant.parse("2026-01-01T00:00:00Z"));
        BloodRequest urgentNew = request("urgent", Instant.parse("2026-02-01T00:00:00Z"));
        BloodRequest critical = request("critical", Instant.parse("2026-03-01T00:00:00Z"));
        BloodRequest urgentOld = request("urgent", Instant.parse("2026-01-01T00:00:00Z"));

        RequestPriorityQueue queue = new RequestPriorityQueue();
        queue.add(normal);
        queue.add(urgentNew);
        queue.add(critical);
        queue.add(urgentOld);

        assertThat(queue.orderedRequests()).containsExactly(critical, urgentOld, urgentNew, normal);
        assertThat(queue.size()).isEqualTo(4);
        assertThat(queue.poll()).isSameAs(critical);
    }

    private static BloodRequest request(String urgency, Instant createdAt) throws ReflectiveOperationException {
        BloodRequest request = new BloodRequest(UUID.randomUUID(), UUID.randomUUID(), "Patient", "O+",
                "Hospital", "Address", "City", null, 1, "Contact", "5551234567", urgency,
                java.time.LocalDate.now(), "pending", null, true, false);
        Field field = BloodRequest.class.getDeclaredField("createdAt");
        field.setAccessible(true);
        field.set(request, createdAt);
        return request;
    }
}
