package com.munaysukha.ventas.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import java.util.Collections;

@Service
@RequiredArgsConstructor
public class StockRedisService {

    private final StringRedisTemplate redisTemplate;

    private static final String LUA_DECREMENT_IF_ENOUGH =
            "local current = redis.call('GET', KEYS[1]) " +
            "if not current then return -2 end " +
            "if tonumber(current) < tonumber(ARGV[1]) then return -1 end " +
            "return redis.call('DECRBY', KEYS[1], ARGV[1])";

    public void setStock(Long productoId, int cantidad) {
        redisTemplate.opsForValue().set("stock:" + productoId, String.valueOf(cantidad));
    }

    public int getStock(Long productoId) {
        String val = redisTemplate.opsForValue().get("stock:" + productoId);
        return val != null ? Integer.parseInt(val) : 0;
    }

    public boolean descontarAtomico(Long productoId, int cantidad) {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>(LUA_DECREMENT_IF_ENOUGH, Long.class);
        Long result = redisTemplate.execute(
                script,
                Collections.singletonList("stock:" + productoId),
                String.valueOf(cantidad)
        );
        return result != null && result >= 0;
    }

    public void devolverStock(Long productoId, int cantidad) {
        redisTemplate.opsForValue().increment("stock:" + productoId, cantidad);
    }
}
