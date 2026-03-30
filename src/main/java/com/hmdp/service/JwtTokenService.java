package com.hmdp.service;

import com.hmdp.dto.UserDTO;
import com.hmdp.utils.RedisConstants;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class JwtTokenService {

    @Value("${hmdp.jwt.secret}")
    private String secret;

    @Value("${hmdp.jwt.expire-minutes}")
    private long expireMinutes;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    private SecretKey signKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("hmdp.jwt.secret 长度至少 32 字节（256 bit）以满足 HS256");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String createToken(UserDTO user) {
        String jti = UUID.randomUUID().toString();
        Date now = new Date();
        Date exp = new Date(now.getTime() + expireMinutes * 60_000);
        return Jwts.builder()
                .setId(jti)
                .setSubject(String.valueOf(user.getId()))
                .claim("nickName", user.getNickName())
                .claim("icon", user.getIcon())
                .setIssuedAt(now)
                .setExpiration(exp)
                .signWith(signKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public boolean isJtiBlacklisted(String jti) {
        Boolean exists = stringRedisTemplate.hasKey(RedisConstants.JWT_BLACKLIST_KEY + jti);
        return Boolean.TRUE.equals(exists);
    }

    /**
     * 校验签名与过期时间，并检查 jti 是否在黑名单。
     */
    public Claims parseValidClaims(String token) {
        JwtParser parser = Jwts.parserBuilder()
                .setSigningKey(signKey())
                .build();
        Claims claims = parser.parseClaimsJws(token).getBody();
        String jti = claims.getId();
        if (jti != null && isJtiBlacklisted(jti)) {
            throw new JwtException("token revoked");
        }
        return claims;
    }

    /**
     * 将令牌记入黑名单，TTL 不超过该令牌自然过期剩余时间。
     */
    public void blacklistJti(String jti, Date tokenExpiration) {
        if (jti == null || tokenExpiration == null) {
            return;
        }
        long ttlSeconds = (tokenExpiration.getTime() - System.currentTimeMillis()) / 1000;
        if (ttlSeconds <= 0) {
            return;
        }
        stringRedisTemplate.opsForValue().set(
                RedisConstants.JWT_BLACKLIST_KEY + jti,
                "1",
                ttlSeconds,
                TimeUnit.SECONDS
        );
    }

    public UserDTO claimsToUserDto(Claims claims) {
        UserDTO dto = new UserDTO();
        dto.setId(Long.parseLong(claims.getSubject()));
        dto.setNickName(claims.get("nickName", String.class));
        dto.setIcon(claims.get("icon", String.class));
        return dto;
    }

    /**
     * 登出时调用：仍合法且未拉黑的令牌写入黑名单；已过期或无效则忽略。
     */
    public void revokeIfActive(String token) {
        if (token == null || token.isEmpty()) {
            return;
        }
        try {
            Claims claims = parseValidClaims(token);
            blacklistJti(claims.getId(), claims.getExpiration());
        } catch (ExpiredJwtException ignored) {
        } catch (JwtException ignored) {
        }
    }
}
