package com.library.notification;

/** The delivery routes the library can use to reach a patron. */
public enum NotificationChannel {

    /** Printed at the circulation desk. */
    CONSOLE,

    /** Sent to the patron's registered email address. */
    EMAIL,

    /** Sent to the patron's registered mobile number. */
    SMS
}
