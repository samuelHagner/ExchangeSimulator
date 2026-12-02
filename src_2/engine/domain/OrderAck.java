// Accepted, pending or rejected with enum and says reason.

package engine.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * OrderAck – the order acknowledgement returned by MatchingEngine.place().
 * 
 */
public class OrderAck {
    public enum Status { ACCEPTED, PENDING, REJECTED }

    private final UUID requestId;
    private final UUID orderId;
    private final int accountId;
    private final Status status;
    private final String rejectReason;
    private final Instant timestamp;

    public OrderAck(UUID requestId, UUID orderId, int accountId, Status status, String rejectReason, Instant timestamp) {
        this.requestId = requestId;
        this.orderId = orderId;
        this.accountId = accountId;
        this.status = status;
        this.rejectReason = rejectReason;
        this.timestamp = timestamp;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public int getAccountId() {
        return accountId;
    }

    public Status getStatus() {
        return status;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}
