package com.ga.gatekeeper.config;

import com.ga.gatekeeper.security.CookieProperties;
import com.ga.gatekeeper.security.JwtProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({
        JwtProperties.class,
        CookieProperties.class,
        TokenProperties.class,
        MailProperties.class,
        EncryptionProperties.class,
        GatewayProperties.class,
        AvatarStorageProperties.class
})
public class JwtConfig {
}
