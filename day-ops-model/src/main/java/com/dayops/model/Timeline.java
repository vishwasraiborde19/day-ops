package com.dayops.model;

import java.time.LocalDate;
import java.util.List;

/** The combined family view: one lane per member plus a suggested date range. */
public record Timeline(LocalDate today, LocalDate from, LocalDate to, List<TimelineLane> lanes) {
}
