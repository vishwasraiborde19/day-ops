package com.dayops.social;

import com.dayops.model.Circle;
import java.util.List;
import java.util.Optional;

/** Storage contract owned by social; implementations must store and return copies. */
public interface CircleRepository {

    Circle save(Circle circle);

    Optional<Circle> findById(String id);

    List<Circle> findByMember(String userId);
}
