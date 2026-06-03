package at.martinnetwork.quorummanager.service.impl;

import at.martinnetwork.quorummanager.exceptions.InternalServerException;
import at.martinnetwork.quorummanager.service.CacheService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class CacheServiceImpl implements CacheService {
    private final RedisTemplate<String, Object> redisTemplate;

    public CacheServiceImpl(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public String getImageHash(UUID imageId) {
        String hash = (String) redisTemplate.opsForValue().get(imageId.toString());
        if (hash == null) {
            throw new InternalServerException("Image hash of " + imageId + " not found in cache");
        }
        return hash;
    }

    @Override
    public void cacheImageHash(UUID imageId, String hash) {
        redisTemplate.opsForValue().set(imageId.toString(), hash);
    }
}
