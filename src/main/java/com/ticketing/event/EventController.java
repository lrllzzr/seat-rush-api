package com.ticketing.event;

import java.util.List;

import com.ticketing.common.SeatHoldService;
import com.ticketing.common.SeatUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events")
public class EventController {
    private static final Logger log = LoggerFactory.getLogger(EventController.class);
    private final EventRepository eventRepository;
    private final SeatHoldService seatHoldService;

    public EventController(EventRepository eventRepository, SeatHoldService seatHoldService) {
        this.eventRepository = eventRepository;
        this.seatHoldService = seatHoldService;
    }

    public record EventResponse(Long id, String name) {}

    @GetMapping
    public List<EventResponse> list() {
        return eventRepository.findAll().stream()
                .map(e -> new EventResponse(e.getId(), e.getName()))
                .toList();
    }

    /** 선점 성공 응답. expiresIn = 선점이 풀리기까지 남은 초 */
    public record HoldResponse(long seatId, long expiresIn) {}

    @PostMapping("/{eventId}/seats/{seatId}/hold")
    public HoldResponse hold(@PathVariable Long eventId, @PathVariable Long seatId, @RequestParam String userId) {
        if (!seatHoldService.hold(eventId, seatId, userId)) {
            throw new SeatUnavailableException(List.of(seatId)); // 이미 누가 선점 → 409
        }
        return seatHoldService.ttlSeconds(eventId, seatId);
    }

    /** 내 선점 목록: [{seatId, expiresIn}, ...] */
    @GetMapping("/{eventId}/myHolds")
    public List<HoldResponse> myHolds(@PathVariable Long eventId, @RequestParam String userId) {
        return seatHoldService.myHolds(eventId, userId);
    }

    @DeleteMapping("/{eventId}/seats/{seatId}/hold")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable Long eventId, @PathVariable Long seatId, @RequestParam String userId) {
        seatHoldService.releaseIfHeldBy(eventId, seatId, userId);
    }
}
