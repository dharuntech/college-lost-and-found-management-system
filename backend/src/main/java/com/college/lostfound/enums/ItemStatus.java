package com.college.lostfound.enums;

/** Lifecycle of an officially registered found item. Only AVAILABLE items are public. */
public enum ItemStatus {
    SUBMITTED,
    RECEIVED,
    AVAILABLE,
    RETURNED,
    ARCHIVED
}
