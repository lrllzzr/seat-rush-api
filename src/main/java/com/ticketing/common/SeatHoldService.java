package com.ticketing.common;

import com.ticketing.event.EventController;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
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
        if(Boolean.TRUE.equals(ok)) {
            indexHold(eventId, seatId, userId);
        }
        return Boolean.TRUE.equals(ok);
    }

    private void indexHold(Long eventId, Long seatId, String userId) {
        long expiresAt = System.currentTimeMillis() / 1000 + HOLD_TTL.toSeconds();
        redis.opsForZSet().add(userKey(eventId, userId), String.valueOf(seatId), expiresAt);
        redis.expire(userKey(eventId, userId), HOLD_TTL);
    }

    /** 내 선점 목록. 만료된 항목은 먼저 지우고, 좌석별 남은 초를 돌려준다. */
    public List<EventController.HoldResponse> myHolds(Long eventId, String userId) {
        String key = userKey(eventId, userId);
        // 지금시간
        long now = System.currentTimeMillis() / 1000;
        // userKey(member) 와 점수(score)로 제거 (해당 userId의 만료된 좌석 제거)
        // ZSet에는 key && 멤버와 score만 저장 가능
        redis.opsForZSet().removeRangeByScore(key, 0, now);
        Set<ZSetOperations.TypedTuple<String>> list = redis.opsForZSet().rangeWithScores(key, 0, -1);
        List<EventController.HoldResponse> result = new ArrayList<>();
        if (list == null) {
            return result;
        }
        for(ZSetOperations.TypedTuple<String> tuple : list) {
            Long seatId = Long.parseLong(tuple.getValue());
            long expiresIn = tuple.getScore().longValue() - now;
            result.add(new EventController.HoldResponse(seatId, expiresIn));
        }
        return result;
    }

    /** 이 좌석을 내가 잡고 있는지 */
    public boolean isHeldBy(Long eventId, Long seatId, String userId) {
        return userId.equals(redis.opsForValue().get(key(eventId, seatId)));
    }

    /** 내가 선점한 좌석만 해제 (남의 선점은 건드리지 않는다) */
    public void releaseIfHeldBy(Long eventId, Long seatId, String userId) {
        if (isHeldBy(eventId, seatId, userId)) {
            release(eventId, seatId, userId);
        }
    }

    /** 선점 해제 */
    public void release(Long eventId, long seatId, String userId) {
        redis.delete(key(eventId, seatId));
        redis.opsForZSet().remove(userKey(eventId, userId), String.valueOf(seatId));
    }

    public EventController.HoldResponse ttlSeconds(long eventId, long seatId){
        return new EventController.HoldResponse(seatId, redis.getExpire(key(eventId, seatId), TimeUnit.SECONDS));
    }
}
