package co.iagro.security;

import java.util.List;
import java.util.Optional;

/** Servicio de autenticación (CA1): valida credenciales y emite la sesión con su token. */
public class AuthService {
    private final List<User> users;

    public AuthService(List<User> users) {
        this.users = List.copyOf(users);
    }

    public Optional<Session> login(String email, String password, long nowMs) {
        String e = email == null ? "" : email.trim().toLowerCase();
        return users.stream()
                .filter(u -> u.email().equals(e) && u.checkPassword(password == null ? "" : password))
                .findFirst()
                .map(u -> Session.create(u, nowMs));
    }

    public List<User> users() {
        return users;
    }
}
