package com.dayops.identity;

import com.dayops.model.User;
import java.util.List;
import java.util.Optional;

/** Public API of the identity module. */
public interface IdentityService {

    /** Registers an adult account. */
    User register(String username, String password, String displayName);

    /** Checks credentials for an adult (password) or a child (PIN). */
    User authenticate(String username, String secret);

    /** An adult creates a child profile; the child signs in with username + PIN. */
    User createChild(String guardianId, String displayName, String username, String pin);

    List<User> childrenOf(String guardianId);

    Optional<User> findById(String id);

    Optional<User> findByUsername(String username);
}
