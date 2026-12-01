package es.daw2a.bshipalong.security;

import es.daw2a.bshipalong.repository.AppUserRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;

/**
 * Carga la cuenta para que Spring Security compare la contraseña.
 * Las cuentas anteriores a V6 (sin hash) se tratan como inexistentes.
 * Los roles no se convierten en autoridades: la autorización por rol
 * todavía no forma parte de esta guía.
 */
public class AppUserDetailsService implements UserDetailsService {
    private final AppUserRepository users;

    public AppUserDetailsService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        var account = users.findByUsername(username)
                .filter(user -> user.getPasswordHash() != null)
                .orElseThrow(() -> new UsernameNotFoundException("Unknown or unusable account"));
        return User.withUsername(account.getUsername())
                .password(account.getPasswordHash())
                .authorities(List.of())
                .build();
    }
}
