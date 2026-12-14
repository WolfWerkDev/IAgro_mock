package co.iagro.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Usuario de demostración. La contraseña se conserva solo como hash SHA-256. */
public class User {
    private final String email;
    private final String passwordHash;
    private final Role role;
    private final String name;
    private final List<String> farmIds;

    public User(String email, String password, Role role, String name, List<String> farmIds) {
        this.email = email.toLowerCase();
        this.passwordHash = hash(password);
        this.role = role;
        this.name = name;
        this.farmIds = List.copyOf(farmIds);
    }

    static String hash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean checkPassword(String password) {
        return passwordHash.equals(hash(password));
    }

    public String email() {
        return email;
    }

    public Role role() {
        return role;
    }

    public String name() {
        return name;
    }

    public List<String> farmIds() {
        return farmIds;
    }
}
