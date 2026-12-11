package com.toyota.diagnostico.infrastructure.security;

import com.toyota.diagnostico.application.security.AuthUser;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

public class AppAuthentication extends AbstractAuthenticationToken {

    private final AuthUser user;
    private final UUID tokenId;
    private final Instant tokenExpiresAt;

    public AppAuthentication(AuthUser user, Collection<? extends GrantedAuthority> authorities,
                             UUID tokenId, Instant tokenExpiresAt) {
        super(authorities);
        this.user = user;
        this.tokenId = tokenId;
        this.tokenExpiresAt = tokenExpiresAt;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return user;
    }

    public AuthUser user() {
        return user;
    }

    public UUID tokenId() {
        return tokenId;
    }

    public Instant tokenExpiresAt() {
        return tokenExpiresAt;
    }
}
