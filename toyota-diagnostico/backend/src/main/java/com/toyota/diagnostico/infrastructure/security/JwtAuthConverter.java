package com.toyota.diagnostico.infrastructure.security;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.domain.model.User;
import com.toyota.diagnostico.infrastructure.persistence.RevokedTokenRepository;
import com.toyota.diagnostico.infrastructure.persistence.UserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Convierte un JWT ya validado (firma, expiración, emisor) en la identidad de la aplicación.
 * Los roles y permisos se leen de la base de datos: deshabilitar un usuario o quitarle un rol
 * surte efecto de inmediato, y un token revocado (logout) deja de servir.
 */
@Component
public class JwtAuthConverter implements Converter<Jwt, AppAuthentication> {

    private final UserRepository users;
    private final RevokedTokenRepository revokedTokens;

    public JwtAuthConverter(UserRepository users, RevokedTokenRepository revokedTokens) {
        this.users = users;
        this.revokedTokens = revokedTokens;
    }

    @Override
    public AppAuthentication convert(Jwt jwt) {
        UUID tokenId = parse(jwt.getId());
        UUID userId = parse(jwt.getSubject());
        if (tokenId == null || userId == null || revokedTokens.existsById(tokenId)) {
            throw new InvalidBearerTokenException("Token no válido");
        }
        User user = users.findById(userId)
                .filter(User::isEnabled)
                .orElseThrow(() -> new InvalidBearerTokenException("Token no válido"));

        AuthUser authUser = AuthUser.from(user);
        List<SimpleGrantedAuthority> authorities = authUser.roles().stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        return new AppAuthentication(authUser, authorities, tokenId, jwt.getExpiresAt());
    }

    private static UUID parse(String value) {
        try {
            return value == null ? null : UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
