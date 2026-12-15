package com.ticketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketing.common.SeatHoldService;
import com.ticketing.common.SeatUnavailableException;
import com.ticketing.event.EventRepository;
import com.ticketing.reservation.ReservationService;
import com.ticketing.seat.Seat;
import com.ticketing.seat.SeatRepository;
import com.ticketing.seat.SeatStatus;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** 주의: 로컬 Redis(localhost:6379)가 떠 있어야 한다. */
@SpringBootTest
class ReservationConcurrencyTest {
    @Autowired ReservationService service;
    @Autowired SeatRepository seatRepository;
    @Autowired EventRepository eventRepository;
    @Autowired SeatHoldService seatHoldService;

    @Test
    void 같은_좌석에_동시_요청해도_한_명만_성공한다() throws Exception {
        Long eventId = eventRepository.findAll().get(0).getId();
        Long seatId = seatRepository.findByEventIdOrderByRowLabelAscSeatNumberAsc(eventId).get(0).getId();
        seatHoldService.release(eventId, seatId);

        int threads = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();

        List<Future<?>> futures = new java.util.ArrayList<>();
        for (int i = 0; i < threads; i++) {
            String user = "user" + i;
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    // 선점(Redis) → 확정(DB)
                    if (!seatHoldService.hold(eventId, seatId, user)) {
                        throw new SeatUnavailableException(List.of(seatId));
                    }
                    service.reserve(eventId, user, List.of(seatId));
                    success.incrementAndGet();
                } catch (SeatUnavailableException e) {
                    conflict.incrementAndGet();
                }
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(success.get()).isEqualTo(1);
        assertThat(conflict.get()).isEqualTo(threads - 1);
        Seat seat = seatRepository.findById(seatId).orElseThrow();
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.RESERVED);
    }

    @Test
    void 일부_좌석이_실패하면_전체_롤백된다() {
        Long eventId = eventRepository.findAll().get(0).getId();
        List<Seat> seats = seatRepository.findByEventIdOrderByRowLabelAscSeatNumberAsc(eventId);
        Long taken = seats.get(5).getId();
        Long free = seats.get(6).getId();
        seatHoldService.release(eventId, taken);
        seatHoldService.release(eventId, free);

        seatHoldService.hold(eventId, taken, "first");
        service.reserve(eventId, "first", List.of(taken));

        // first의 선점 키는 커밋 후 삭제되므로 second도 선점은 통과한다.
        // 하지만 DB 단계에서 taken이 실패 → 전체 롤백되어야 한다.
        seatHoldService.hold(eventId, free, "second");
        seatHoldService.hold(eventId, taken, "second");
        try {
            service.reserve(eventId, "second", List.of(free, taken));
        } catch (SeatUnavailableException expected) {
        }
        seatHoldService.release(eventId, free);
        seatHoldService.release(eventId, taken);

        assertThat(seatRepository.findById(free).orElseThrow().getStatus()).isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    void 선점하지_않은_좌석은_예약할_수_없다() {
        Long eventId = eventRepository.findAll().get(0).getId();
        Long seatId = seatRepository.findByEventIdOrderByRowLabelAscSeatNumberAsc(eventId).get(10).getId();
        seatHoldService.release(eventId, seatId);

        assertThatThrownBy(() -> service.reserve(eventId, "nobody", List.of(seatId)))
                .isInstanceOf(SeatUnavailableException.class);
    }

    @Test
    void 다른_사람이_선점한_좌석은_예약할_수_없다() {
        Long eventId = eventRepository.findAll().get(0).getId();
        Long seatId = seatRepository.findByEventIdOrderByRowLabelAscSeatNumberAsc(eventId).get(11).getId();
        seatHoldService.release(eventId, seatId);

        assertThat(seatHoldService.hold(eventId, seatId, "owner")).isTrue();
        assertThat(seatHoldService.hold(eventId, seatId, "other")).isFalse();
        assertThatThrownBy(() -> service.reserve(eventId, "other", List.of(seatId)))
                .isInstanceOf(SeatUnavailableException.class);

        seatHoldService.release(eventId, seatId);
    }
}
