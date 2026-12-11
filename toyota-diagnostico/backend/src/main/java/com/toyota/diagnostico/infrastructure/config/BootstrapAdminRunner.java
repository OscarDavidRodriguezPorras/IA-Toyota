package com.toyota.diagnostico.infrastructure.config;

import com.toyota.diagnostico.application.service.AuditService;
import com.toyota.diagnostico.domain.model.AuditEventType;
import com.toyota.diagnostico.domain.model.Role;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.domain.model.User;
import com.toyota.diagnostico.infrastructure.persistence.RoleRepository;
import com.toyota.diagnostico.infrastructure.persistence.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final AppProperties properties;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public BootstrapAdminRunner(AppProperties properties, UserRepository users, RoleRepository roles,
                                PasswordEncoder passwordEncoder, AuditService audit) {
        this.properties = properties;
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        AppProperties.Bootstrap config = properties.bootstrap();
        if (isBlank(config.adminUsername()) || isBlank(config.adminPassword()) || isBlank(config.adminEmail())) {
            log.warn("No existen usuarios y no se definió BOOTSTRAP_ADMIN_USERNAME / _PASSWORD / _EMAIL: "
                    + "no será posible iniciar sesión hasta crear un administrador.");
            return;
        }
        if (config.adminPassword().length() < 12) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD debe tener al menos 12 caracteres");
        }
        Role role = roles.findByName(Roles.ADMINISTRADOR_PLATAFORMA)
                .orElseThrow(() -> new IllegalStateException("Falta el rol ADMINISTRADOR_PLATAFORMA"));

        User admin = new User(config.adminUsername().trim(), config.adminEmail().trim(),
                "Administrador inicial", passwordEncoder.encode(config.adminPassword()));
        admin.getRoles().add(role);
        users.save(admin);

        audit.record(AuditEventType.BOOTSTRAP_ADMIN_CREATED, null, "USER", admin.getId().toString(),
                "username=" + admin.getUsername());
        log.info("Administrador inicial '{}' creado.", admin.getUsername());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
