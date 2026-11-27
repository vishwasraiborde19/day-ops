package com.dayops.identity;

import com.dayops.model.User;
import java.util.List;
import java.util.Optional;

/** Storage contract owned by identity; implemented by a persistence module. */
public interface UserRepository {

    User save(User user);

    Optional<User> findById(String id);

    Optional<User> findByUsername(String username);

    List<User> findByGuardianId(String guardianId);

}
