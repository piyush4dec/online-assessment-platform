package com.chalknboard.auth.infra;

import com.chalknboard.auth.domain.ports.JwtPort;
import com.chalknboard.auth.domain.PasswordResetRepository;
import com.chalknboard.auth.domain.TokenStore;
import com.chalknboard.auth.domain.UserRepository;
import com.chalknboard.shared.domain.TokenVerifier;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Composition root for the auth context: binds domain ports to their adapters. */
@Configuration
class AuthConfig {

    @Bean
    UserRepository userRepository(UserJpaRepository jpa) {
        return new UserJpaAdapter(jpa);
    }

    @Bean
    PasswordResetRepository passwordResetRepository(PasswordResetJpaRepository jpa) {
        return new PasswordResetJpaAdapter(jpa);
    }

    @Bean
    JwtPort jwtPort(RsaJwt rsaJwt, StringRedisTemplate redis,
                    @Value("${chalknboard.jwt.access-token-ttl:15m}") Duration accessTtl,
                    @Value("${chalknboard.jwt.candidate-token-ttl:3h}") Duration candidateTtl) {
        return new JwtAdapter(rsaJwt, redis, accessTtl, candidateTtl);
    }

    @Bean
    TokenStore tokenStore(StringRedisTemplate redis,
                          @Value("${chalknboard.refresh.ttl:7d}") Duration refreshTtl) {
        return new RedisTokenStore(redis, refreshTtl);
    }

    @Bean
    TokenVerifier tokenVerifier(JwtPort jwtPort) {
        return new JwtTokenVerifier(jwtPort);
    }

    @Bean
    RsaJwt rsaJwt(@Value("${chalknboard.jwt.private-key}") String privateKey,
                  @Value("${chalknboard.jwt.public-key}") String publicKey,
                  @Value("${chalknboard.jwt.issuer}") String issuer,
                  java.time.Clock clock) {
        return new RsaJwt(RsaKeys.parsePrivateKey(privateKey), RsaKeys.parsePublicKey(publicKey),
                issuer, clock);
    }
}
