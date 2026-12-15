package com.ticketing.reservation;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    List<Reservation> findByUserIdAndStatusOrderByIdDesc(String userId, Reservation.Status status);
    long countBySeatIdAndStatus(Long seatId, Reservation.Status status);
}
