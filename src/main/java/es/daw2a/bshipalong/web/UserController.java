package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.domain.AppRole;
import es.daw2a.bshipalong.repository.AppUserRepository;
import es.daw2a.bshipalong.security.RegistrationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {
    public record UserResponse(Long id, String username, List<String> roles) {}

    private final AppUserRepository users;
    private final RegistrationService registrationService;

    public UserController(AppUserRepository users, RegistrationService registrationService) {
        this.users = users;
        this.registrationService = registrationService;
    }

    @GetMapping
    public List<UserResponse> list() {
        return users.findAllWithRoles().stream()
                .map(user -> new UserResponse(user.getId(), user.getUsername(),
                        user.getRoles().stream().map(AppRole::getName).sorted().toList()))
                .toList();
    }

    @PostMapping
    public ResponseEntity<AuthController.RegistrationResponse> create(
            @Valid @RequestBody AuthController.RegistrationRequest request) {
        registrationService.register(request.username(), request.password());
        return ResponseEntity.status(201).body(new AuthController.RegistrationResponse(request.username()));
    }
}
