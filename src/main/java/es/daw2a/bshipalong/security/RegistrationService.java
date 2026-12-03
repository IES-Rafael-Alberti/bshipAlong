package es.daw2a.bshipalong.security;

import es.daw2a.bshipalong.domain.AppUser;
import es.daw2a.bshipalong.repository.AppUserRepository;
import es.daw2a.bshipalong.repository.AppRoleRepository;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {
    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final AppRoleRepository roles;

    public RegistrationService(AppUserRepository users, PasswordEncoder encoder, AppRoleRepository roles) {
        this.users = users;
        this.encoder = encoder;
        this.roles = roles;
    }

    @Transactional
    public void register(String username, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password exceeds 72 UTF-8 bytes");
        }
        var user = new AppUser(username);
        user.changePasswordHash(encoder.encode(password));
        user.addRole(roles.findByName("PLAYER")
                .orElseThrow(() -> new IllegalStateException("PLAYER role is missing")));
        try {
            // The database constraint also resolves simultaneous registrations.
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof SQLException sql && isUsernameViolation(sql)) {
                    throw new IllegalStateException("Username already exists");
                }
            }
            throw ex;
        }
    }

    private boolean isUsernameViolation(SQLException sql) {
        if (!"23505".equals(sql.getSQLState()) || sql.getMessage() == null) {
            return false;
        }
        String message = sql.getMessage().toLowerCase(Locale.ROOT);
        int start = message.indexOf('"');
        int end = start < 0 ? -1 : message.indexOf('"', start + 1);
        if (end < 0) {
            return false;
        }
        String constraint = message.substring(start + 1, end);
        // H2 includes an index suffix; PostgreSQL reports the constraint name.
        return constraint.matches("(?:[a-z0-9_-]+\\.)?uk_app_user_username(?:\\s+index\\s.*)?");
    }
}
