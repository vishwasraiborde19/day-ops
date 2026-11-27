package com.dayops.kernel;

import java.util.UUID;

/** Id generation in one place so the strategy can change without touching modules. */
public final class Ids {

    private Ids() {
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }
}
