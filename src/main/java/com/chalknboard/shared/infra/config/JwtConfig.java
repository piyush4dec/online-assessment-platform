package com.chalknboard.shared.infra.config;

import com.chalknboard.shared.infra.jwt.RsaJwt;
import com.chalknboard.shared.infra.jwt.RsaKeys;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Single RS256 token service shared by every context that issues or verifies JWTs. */
@Configuration
public class JwtConfig {

    @Bean
    RsaJwt rsaJwt(@Value("${chalknboard.jwt.private-key}") String privateKey,
                  @Value("${chalknboard.jwt.public-key}") String publicKey,
                  @Value("${chalknboard.jwt.issuer}") String issuer,
                  Clock clock) {
        return new RsaJwt(RsaKeys.parsePrivateKey(privateKey), RsaKeys.parsePublicKey(publicKey), issuer, clock);
    }
}
