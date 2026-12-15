package com.ticketing.reservation;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "reservation", indexes = @Index(columnList = "user_id"))
public class Reservation {
    public enum Status { ACTIVE, CANCELED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "seat_id", nullable = false)
    private Long seatId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.ACTIVE;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Reservation() {}

    public Reservation(Long eventId, Long seatId, String userId) {
        this.eventId = eventId;
        this.seatId = seatId;
        this.userId = userId;
    }

    public void cancel() { this.status = Status.CANCELED; }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public Long getSeatId() { return seatId; }
    public String getUserId() { return userId; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
