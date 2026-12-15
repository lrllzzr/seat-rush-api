package com.ticketing.common;

import com.ticketing.event.Event;
import com.ticketing.event.EventRepository;
import com.ticketing.seat.Seat;
import com.ticketing.seat.SeatRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** 테스트 전용 시드 데이터: 이벤트 1개 + 좌석 (A~E열 x 10석). 운영/로컬 앱에서는 DB 데이터만 사용한다. */
@Component
public class TestDataInitializer implements CommandLineRunner {
    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;

    public TestDataInitializer(EventRepository eventRepository, SeatRepository seatRepository) {
        this.eventRepository = eventRepository;
        this.seatRepository = seatRepository;
    }

    @Override
    public void run(String... args) {
        if (eventRepository.count() > 0) return;
        Event event = eventRepository.save(new Event("테스트 콘서트"));
        List<Seat> seats = new ArrayList<>();
        for (char row = 'A'; row <= 'E'; row++) {
            for (int n = 1; n <= 10; n++) {
                seats.add(new Seat(event.getId(), String.valueOf(row), n));
            }
        }
        seatRepository.saveAll(seats);
    }
}
