package com.dayops.model;

public enum ShareMode {
    /** Only the owner (and parents of a child) see the goal in detail. */
    PRIVATE,
    /** Everyone who shares a circle with the owner. */
    SHARED_ALL,
    /** Only the people listed in the privacy setting. */
    SELECTED
}
