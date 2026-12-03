package es.daw2a.bshipalong.config;

import es.daw2a.bshipalong.domain.AppUser;
import es.daw2a.bshipalong.repository.AppRoleRepository;
import es.daw2a.bshipalong.repository.AppUserRepository;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
public class DemoAdminRunner implements CommandLineRunner {
    private final AppUserRepository users;
    private final AppRoleRepository roles;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    public DemoAdminRunner(AppUserRepository users, AppRoleRepository roles, PasswordEncoder encoder,
            @Value("${app.demo.admin.username:#{null}}") String username,
            @Value("${app.demo.admin.password:#{null}}") String password) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
        if (username == null && password == null) {
            return;
        }
        if (username == null || password == null || username.isBlank() || password.isBlank()
                || username.length() > 80 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Invalid demo admin credentials");
        }
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (username == null || users.findByUsername(username).isPresent()) {
            return;
        }
        var admin = new AppUser(username);
        admin.changePasswordHash(encoder.encode(password));
        admin.addRole(roles.findByName("ADMIN")
                .orElseThrow(() -> new IllegalStateException("ADMIN role is missing")));
        users.saveAndFlush(admin);
    }
}
