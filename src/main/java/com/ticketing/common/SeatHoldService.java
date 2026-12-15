package com.ticketing.common;

import com.ticketing.event.EventController;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class SeatHoldService {
    private static final Duration HOLD_TTL = Duration.ofMinutes(5);
    private final StringRedisTemplate redis;

    public SeatHoldService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    private String key(Long eventId, Long SeatId) {
        return "hold:seat:" + eventId + ":" + SeatId;
    }

    private String userKey(Long eventId, String userId) {
        return "hold:user:" + eventId + ":" + userId;
    }

    /** 선점 시도. 이미 누가 잡았으면 false */
    public boolean hold(Long eventId, Long seatId, String userId) {
        Boolean ok = redis.opsForValue()
                .setIfAbsent(key(eventId, seatId), userId, HOLD_TTL);
        return Boolean.TRUE.equals(ok);
    }

    /** 이 좌석을 내가 잡고 있는지 */
    public boolean isHeldBy(Long eventId, Long seatId, String userId) {
        return userId.equals(redis.opsForValue().get(key(eventId, seatId)));
    }

    /** 내가 선점한 좌석만 해제 (남의 선점은 건드리지 않는다) */
    public void releaseIfHeldBy(Long eventId, Long seatId, String userId) {
        if (isHeldBy(eventId, seatId, userId)) {
            release(eventId, seatId);
        }
    }

    /** 선점 해제 */
    public void release(Long eventId, long seatId) {
        redis.delete(key(eventId, seatId));
    }

    public EventController.HoldResponse ttlSeconds(long eventId, long seatId){
        return new EventController.HoldResponse(seatId, redis.getExpire(key(eventId, seatId), TimeUnit.SECONDS));
    }
}
