package com.ticketing.seat;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByEventIdOrderByRowLabelAscSeatNumberAsc(Long eventId);

    /**
     * 조건부 UPDATE 로 좌석을 원자적으로 선점한다.
     * AVAILABLE 인 경우에만 갱신되므로, 동시 요청 중 정확히 하나만 1을 반환받는다.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Seat s set s.status = com.ticketing.seat.SeatStatus.RESERVED " +
            "where s.id = :id and s.eventId = :eventId " +
            "and s.status = com.ticketing.seat.SeatStatus.AVAILABLE")
    int markReserved(@Param("eventId") Long eventId, @Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Seat s set s.status = com.ticketing.seat.SeatStatus.AVAILABLE " +
            "where s.id = :id and s.status = com.ticketing.seat.SeatStatus.RESERVED")
    int markAvailable(@Param("id") Long id);
}
