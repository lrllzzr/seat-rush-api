package com.ticketing.reservation;

import com.ticketing.common.NotFoundException;
import com.ticketing.common.SeatHoldService;
import com.ticketing.common.SeatUnavailableException;
import com.ticketing.event.EventRepository;
import com.ticketing.seat.SeatRepository;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ReservationService {
    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);
    public static final int MAX_SEATS_PER_RESERVATION = 4;

    private final ReservationRepository reservationRepository;
    private final SeatRepository seatRepository;
    private final EventRepository eventRepository;
    private final SeatHoldService seatHoldService;

    public ReservationService(ReservationRepository reservationRepository,
                              SeatRepository seatRepository,
                              EventRepository eventRepository,
                              SeatHoldService seatHoldService) {
        this.reservationRepository = reservationRepository;
        this.seatRepository = seatRepository;
        this.eventRepository = eventRepository;
        this.seatHoldService = seatHoldService;

    }

    /** 전부 성공하거나 전부 실패(롤백)한다. */
    @Transactional
    public List<Reservation> reserve(Long eventId, String userId, List<Long> seatIds) {
        List<Long> ids = seatIds.stream().distinct().sorted().toList(); // 정렬: 데드락 가능성 감소
        if (ids.isEmpty() || ids.size() > MAX_SEATS_PER_RESERVATION) {
            throw new IllegalArgumentException("좌석은 1~" + MAX_SEATS_PER_RESERVATION + "개까지 선택할 수 있습니다.");
        }
        if (!eventRepository.existsById(eventId)) {
            throw new NotFoundException("존재하지 않는 이벤트입니다: " + eventId);
        }

        // 내가 선점(Redis)한 좌석만 확정할 수 있다. 미선점/만료/타인 선점이면 거절.
        List<Long> notHeld = ids.stream()
                .filter(id -> !seatHoldService.isHeldBy(eventId, id, userId))
                .toList();
        if (!notHeld.isEmpty()) {
            log.warn("[RESERVE] 선점 없음/만료/타인 선점 userId={} seatIds={}", userId, notHeld);
            throw new SeatUnavailableException(notHeld);
        }

        List<Long> failed = new ArrayList<>();
        for (Long seatId : ids) {
            if (seatRepository.markReserved(eventId, seatId) == 0) {
                failed.add(seatId);
            }
        }
        if (!failed.isEmpty()) {
            log.warn("[RESERVE] DB에서 이미 팔린 좌석 userId={} seatIds={}", userId, failed);
            throw new SeatUnavailableException(failed); // 예외 → 선점했던 좌석도 롤백
        }

        List<Reservation> saved = reservationRepository.saveAll(
                ids.stream().map(id -> new Reservation(eventId, id, userId)).toList());
        log.info("[RESERVE] 저장 완료(커밋 전) userId={} seatIds={}", userId, ids);

        // DB 커밋이 성공한 뒤에만 Redis 선점 키를 지운다 (롤백되면 선점 유지)
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                ids.forEach(id -> seatHoldService.release(eventId, id, userId));
            }
        });
        return saved;
    }

    @Transactional
    public void cancel(Long reservationId, String userId) {
        Reservation r = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new NotFoundException("예매를 찾을 수 없습니다: " + reservationId));
        if (!r.getUserId().equals(userId)) {
            throw new NotFoundException("예매를 찾을 수 없습니다: " + reservationId);
        }
        if (r.getStatus() == Reservation.Status.CANCELED) {
            return; // 멱등
        }
        r.cancel();
        seatRepository.markAvailable(r.getSeatId());
        log.info("[CANCEL] 예매 취소 reservationId={} userId={} seatId={}", reservationId, userId, r.getSeatId());
    }

    @Transactional(readOnly = true)
    public List<Reservation> findActiveByUser(String userId) {
        return reservationRepository.findByUserIdAndStatusOrderByIdDesc(userId, Reservation.Status.ACTIVE);
    }
}
