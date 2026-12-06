package com.rentaly.auth.entity;

/**
 * The two kinds of users in the system.
 * Stored in the database as text ("ADMIN" / "USER").
 */
public enum Role {
    ADMIN,
    USER;

    /** Spring Security expects authorities to start with "ROLE_". */
    public String authority() {
        return "ROLE_" + name();
    }
}
