package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.ConflictException;
import com.toyota.diagnostico.application.exception.InvalidRequestException;
import com.toyota.diagnostico.application.exception.NotFoundException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.support.Texts;
import com.toyota.diagnostico.domain.model.AdminEventType;
import com.toyota.diagnostico.domain.model.Asset;
import com.toyota.diagnostico.domain.model.Plant;
import com.toyota.diagnostico.domain.model.Role;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.domain.model.User;
import com.toyota.diagnostico.infrastructure.persistence.AssetRepository;
import com.toyota.diagnostico.infrastructure.persistence.PlantRepository;
import com.toyota.diagnostico.infrastructure.persistence.RoleRepository;
import com.toyota.diagnostico.infrastructure.persistence.UserAdminRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** Gestión de usuarios: solo el Administrador de Plataforma. Nunca registra contraseñas en auditoría. */
@Service
public class UserAdminService {

    public static final Set<String> SORT_FIELDS = Set.of("username", "fullName", "email", "createdAt");

    private final UserAdminRepository users;
    private final RoleRepository roles;
    private final PlantRepository plants;
    private final AssetRepository assets;
    private final PasswordEncoder passwordEncoder;
    private final AccessGuard guard;
    private final AuditService audit;

    public UserAdminService(UserAdminRepository users, RoleRepository roles, PlantRepository plants,
                            AssetRepository assets, PasswordEncoder passwordEncoder,
                            AccessGuard guard, AuditService audit) {
        this.users = users;
        this.roles = roles;
        this.plants = plants;
        this.assets = assets;
        this.passwordEncoder = passwordEncoder;
        this.guard = guard;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<User> list(AuthUser actor, String q, Boolean enabled, String role, Pageable pageable) {
        guard.requireRole(actor, "USER_LIST", Roles.ADMINISTRADOR_PLATAFORMA);
        Specification<User> spec = (root, query, cb) -> cb.conjunction();
        if (q != null && !q.isBlank()) {
            String pattern = Texts.likePattern(q);
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.<String>get("username")), pattern, '\\'),
                    cb.like(cb.lower(root.<String>get("fullName")), pattern, '\\'),
                    cb.like(cb.lower(root.<String>get("email")), pattern, '\\')));
        }
        if (enabled != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("enabled"), enabled));
        }
        if (role != null && !role.isBlank()) {
            String roleName = role.trim();
            spec = spec.and((root, query, cb) -> {
                query.distinct(true);
                return cb.equal(root.join("roles").get("name"), roleName);
            });
        }
        return users.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public User get(AuthUser actor, UUID id) {
        guard.requireRole(actor, "USER_READ", Roles.ADMINISTRADOR_PLATAFORMA);
        return find(id);
    }

    @Transactional
    public User create(AuthUser actor, String username, String email, String fullName, String password,
                       Set<String> roleNames, Set<UUID> plantIds, Set<UUID> assetIds) {
        guard.requireRole(actor, "USER_CREATE", Roles.ADMINISTRADOR_PLATAFORMA);
        String normalizedUsername = username.trim();
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new ConflictException("Ya existe un usuario con ese nombre de usuario");
        }
        if (users.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Ya existe un usuario con ese correo");
        }
        Set<Role> roleEntities = resolveRoles(roleNames);
        Set<UUID> plantSet = plantIds == null ? Set.of() : plantIds;
        Set<UUID> assetSet = assetIds == null ? Set.of() : assetIds;
        validatePlants(plantSet);
        validateAssets(assetSet, plantSet);

        User user = new User(normalizedUsername, normalizedEmail, fullName.trim(), passwordEncoder.encode(password));
        user.getRoles().addAll(roleEntities);
        user.getPlantIds().addAll(plantSet);
        user.getAssetIds().addAll(assetSet);
        users.save(user);

        audit.record(AdminEventType.USER_CREATED, actor, "USER", user.getId().toString(),
                "username=" + normalizedUsername + ";roles=" + sortedNames(roleNames)
                        + ";plantas=" + plantSet.size() + ";activos=" + assetSet.size());
        return user;
    }

    @Transactional
    public User update(AuthUser actor, UUID id, String email, String fullName, boolean enabled) {
        guard.requireRole(actor, "USER_UPDATE", Roles.ADMINISTRADOR_PLATAFORMA);
        User user = find(id);
        if (actor.id().equals(id) && !enabled) {
            throw new ConflictException("No puede deshabilitar su propio usuario");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (!normalizedEmail.equalsIgnoreCase(user.getEmail()) && users.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Ya existe un usuario con ese correo");
        }
        boolean disabling = user.isEnabled() && !enabled;
        user.setEmail(normalizedEmail);
        user.setFullName(fullName.trim());
        user.setEnabled(enabled);
        audit.record(disabling ? AdminEventType.USER_DISABLED : AdminEventType.USER_UPDATED,
                actor, "USER", id.toString(), "username=" + user.getUsername() + ";enabled=" + enabled);
        return user;
    }

    /** Baja lógica: el usuario deja de poder operar de inmediato, pero se conserva su historial. */
    @Transactional
    public void disable(AuthUser actor, UUID id) {
        guard.requireRole(actor, "USER_DISABLE", Roles.ADMINISTRADOR_PLATAFORMA);
        User user = find(id);
        if (actor.id().equals(id)) {
            throw new ConflictException("No puede deshabilitar su propio usuario");
        }
        if (!user.isEnabled()) {
            return;
        }
        user.setEnabled(false);
        audit.record(AdminEventType.USER_DISABLED, actor, "USER", id.toString(), "username=" + user.getUsername());
    }

    @Transactional
    public User setRoles(AuthUser actor, UUID id, Set<String> roleNames) {
        guard.requireRole(actor, "USER_SET_ROLES", Roles.ADMINISTRADOR_PLATAFORMA);
        User user = find(id);
        if (actor.id().equals(id) && !roleNames.contains(Roles.ADMINISTRADOR_PLATAFORMA)) {
            throw new ConflictException("No puede quitarse a sí mismo el rol de administrador de plataforma");
        }
        Set<Role> roleEntities = resolveRoles(roleNames);
        user.getRoles().clear();
        user.getRoles().addAll(roleEntities);
        audit.record(AdminEventType.USER_ROLES_CHANGED, actor, "USER", id.toString(),
                "username=" + user.getUsername() + ";roles=" + sortedNames(roleNames));
        return user;
    }

    @Transactional
    public User setPlants(AuthUser actor, UUID id, Set<UUID> plantIds) {
        guard.requireRole(actor, "USER_SET_PLANTS", Roles.ADMINISTRADOR_PLATAFORMA);
        User user = find(id);
        validatePlants(plantIds);
        if (!user.getAssetIds().isEmpty()) {
            boolean orphan = assets.findAllById(user.getAssetIds()).stream()
                    .anyMatch(a -> !plantIds.contains(a.getPlantId()));
            if (orphan) {
                throw new ConflictException(
                        "El usuario tiene activos asignados de plantas que se están quitando; actualice primero sus activos");
            }
        }
        user.getPlantIds().clear();
        user.getPlantIds().addAll(plantIds);
        audit.record(AdminEventType.USER_PLANTS_CHANGED, actor, "USER", id.toString(),
                "username=" + user.getUsername() + ";plantas=" + plantIds.size());
        return user;
    }

    @Transactional
    public User setAssets(AuthUser actor, UUID id, Set<UUID> assetIds) {
        guard.requireRole(actor, "USER_SET_ASSETS", Roles.ADMINISTRADOR_PLATAFORMA);
        User user = find(id);
        validateAssets(assetIds, new HashSet<>(user.getPlantIds()));
        user.getAssetIds().clear();
        user.getAssetIds().addAll(assetIds);
        audit.record(AdminEventType.USER_ASSETS_CHANGED, actor, "USER", id.toString(),
                "username=" + user.getUsername() + ";activos=" + assetIds.size());
        return user;
    }

    @Transactional
    public void resetPassword(AuthUser actor, UUID id, String newPassword) {
        guard.requireRole(actor, "USER_RESET_PASSWORD", Roles.ADMINISTRADOR_PLATAFORMA);
        User user = find(id);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        audit.record(AdminEventType.USER_PASSWORD_RESET, actor, "USER", id.toString(),
                "username=" + user.getUsername());
    }

    private User find(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }

    private Set<Role> resolveRoles(Set<String> roleNames) {
        Set<Role> result = new HashSet<>();
        for (String name : roleNames) {
            result.add(roles.findByName(name)
                    .orElseThrow(() -> new InvalidRequestException("Rol desconocido: " + name)));
        }
        return result;
    }

    private void validatePlants(Set<UUID> plantIds) {
        if (plantIds.isEmpty()) {
            return;
        }
        List<Plant> found = plants.findAllById(plantIds);
        if (found.size() != plantIds.size()) {
            throw new InvalidRequestException("Alguna de las plantas indicadas no existe");
        }
        if (found.stream().anyMatch(p -> !p.isActive())) {
            throw new InvalidRequestException("No se pueden asignar plantas inactivas");
        }
    }

    private void validateAssets(Set<UUID> assetIds, Set<UUID> userPlantIds) {
        if (assetIds.isEmpty()) {
            return;
        }
        List<Asset> found = assets.findAllById(assetIds);
        if (found.size() != assetIds.size()) {
            throw new InvalidRequestException("Alguno de los activos indicados no existe");
        }
        for (Asset asset : found) {
            if (!asset.isActive()) {
                throw new InvalidRequestException("No se pueden asignar activos inactivos");
            }
            if (!userPlantIds.contains(asset.getPlantId())) {
                throw new InvalidRequestException(
                        "Todo activo asignado debe pertenecer a una planta asignada al usuario");
            }
        }
    }

    private static String sortedNames(Set<String> names) {
        return String.join(",", new TreeSet<>(names));
    }
}
