package com.ticketing.reservation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    public record CreateRequest(
            @NotNull(message = "eventId 는 필수입니다.") Long eventId,
            @NotBlank(message = "userId 는 필수입니다.") String userId,
            @NotEmpty(message = "좌석을 선택해주세요.") List<Long> seatIds) {}

    public record ReservationResponse(Long id, Long eventId, Long seatId, String userId,
                                      Reservation.Status status) {
        static ReservationResponse from(Reservation r) {
            return new ReservationResponse(r.getId(), r.getEventId(), r.getSeatId(), r.getUserId(), r.getStatus());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<ReservationResponse> create(@RequestBody @jakarta.validation.Valid CreateRequest req) {
        return service.reserve(req.eventId(), req.userId(), req.seatIds()).stream()
                .map(ReservationResponse::from).toList();
    }

    @GetMapping
    public List<ReservationResponse> mine(@RequestParam String userId) {
        return service.findActiveByUser(userId).stream().map(ReservationResponse::from).toList();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable Long id, @RequestParam String userId) {
        service.cancel(id, userId);
    }
}
