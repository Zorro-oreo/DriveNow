package com.drivenow.gateway;

import com.drivenow.model.Notification;
import com.drivenow.model.Reservation;
import java.util.List;

public interface SmsService {
    /** UC-22: address the text to the booking's customer and retain its reply target. */
    void send(Reservation reservation, String message);

    /** UC-06: delivered messages for the simulated inbox. */
    List<Notification> getOutbox();

    /** UC-21: attempt each undelivered text again. */
    void retryPending();
}
