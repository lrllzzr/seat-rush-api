package com.ticketing.common;

import java.util.List;

public class SeatUnavailableException extends RuntimeException {
    private final List<Long> seatIds;

    public SeatUnavailableException(List<Long> seatIds) {
        super("이미 선택된 좌석입니다: " + seatIds);
        this.seatIds = seatIds;
    }

    public List<Long> getSeatIds() { return seatIds; }
}
