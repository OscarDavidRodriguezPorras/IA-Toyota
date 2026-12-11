package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.InvalidCredentialsException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.domain.model.AuditEventType;
import com.toyota.diagnostico.domain.model.RevokedToken;
import com.toyota.diagnostico.domain.model.User;
import com.toyota.diagnostico.infrastructure.persistence.RevokedTokenRepository;
import com.toyota.diagnostico.infrastructure.persistence.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository users;
    private final RevokedTokenRepository revokedTokens;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final AuditService audit;
    private final String dummyHash;

    public AuthService(UserRepository users, RevokedTokenRepository revokedTokens,
                       PasswordEncoder passwordEncoder, TokenService tokenService, AuditService audit) {
        this.users = users;
        this.revokedTokens = revokedTokens;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.audit = audit;
        // Para gastar el mismo tiempo cuando el usuario no existe (evita enumerar usuarios por latencia)
        this.dummyHash = passwordEncoder.encode("hash-de-relleno-no-usado");
    }

    public LoginResult login(String username, String password) {
        Optional<User> found = users.findByUsername(username.trim());

        boolean valid;
        if (found.isPresent()) {
            valid = passwordEncoder.matches(password, found.get().getPasswordHash()) && found.get().isEnabled();
        } else {
            passwordEncoder.matches(password, dummyHash);
            valid = false;
        }

        if (!valid) {
            audit.recordIndependent(AuditEventType.LOGIN_FAILED, null, "USER", null, "username=" + username.trim());
            throw new InvalidCredentialsException();
        }

        User user = found.get();
        AuthUser authUser = AuthUser.from(user);
        IssuedToken token = tokenService.issue(user);
        audit.record(AuditEventType.LOGIN_SUCCESS, authUser, "USER", user.getId().toString(), "login");
        return new LoginResult(token.value(), token.expiresAt(), authUser);
    }

    @Transactional
    public void logout(AuthUser actor, UUID tokenId, Instant tokenExpiresAt) {
        revokedTokens.save(new RevokedToken(tokenId, tokenExpiresAt));
        audit.record(AuditEventType.LOGOUT, actor, "USER", actor.id().toString(), "jti=" + tokenId);
    }
}
