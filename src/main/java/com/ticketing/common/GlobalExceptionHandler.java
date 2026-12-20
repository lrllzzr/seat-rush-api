package com.ticketing.common;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ErrorResponse(String code, String message, List<Long> seatIds) {}

    @ExceptionHandler(SeatUnavailableException.class)
    public ResponseEntity<ErrorResponse> seatUnavailable(SeatUnavailableException e) {
        log.warn("[409] SEAT_UNAVAILABLE seatIds={}", e.getSeatIds());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("SEAT_UNAVAILABLE", e.getMessage(), e.getSeatIds()));
    }

    @ExceptionHandler(DuplicateLoginIdException.class)
    public ResponseEntity<ErrorResponse> duplicateLoginId(DuplicateLoginIdException e) {
        log.warn("[409] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("DUPLICATE_LOGIN_ID", e.getMessage(), List.of()));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorResponse> invalidCredentials(InvalidCredentialsException e) {
        log.warn("[401] 로그인 실패");
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ErrorResponse("INVALID_CREDENTIALS", e.getMessage(), List.of()));
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> notFound(NotFoundException e) {
        log.warn("[404] {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse("NOT_FOUND", e.getMessage(), List.of()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, IllegalArgumentException.class})
    public ResponseEntity<ErrorResponse> badRequest(Exception e) {
        String msg = e instanceof MethodArgumentNotValidException m && m.getBindingResult().hasErrors()
                ? m.getBindingResult().getAllErrors().get(0).getDefaultMessage()
                : e.getMessage();
        log.warn("[400] {}", msg);
        return ResponseEntity.badRequest().body(new ErrorResponse("BAD_REQUEST", msg, List.of()));
    }
}
