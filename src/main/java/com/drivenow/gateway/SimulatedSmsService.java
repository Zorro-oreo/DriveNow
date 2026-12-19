package com.drivenow.gateway;

import com.drivenow.data.DataStore;
import com.drivenow.model.Notification;
import com.drivenow.model.Reservation;
import java.time.LocalDateTime;
import java.util.List;

/** The stored delivery flag doubles as a retry queue that survives a restart. */
public final class SimulatedSmsService implements SmsService {
    private final DataStore store = DataStore.getInstance();
    private boolean online = true;

    /** UC-21: simulate a temporary SMS outage. */
    public void setOnline(boolean online) { this.online = online; }

    @Override
    public void send(Reservation reservation, String message) {
        int id = store.getNotifications().stream().mapToInt(Notification::getId).max().orElse(0) + 1;
        Notification text = new Notification(id, reservation.getCustomer(), reservation,
                message, LocalDateTime.now());
        store.addNotification(text);
        deliver(text);
    }

    private void deliver(Notification text) {
        String phone = text.getCustomer().getPhone();
        if (online && phone != null && !phone.isBlank()) text.markDelivered();
    }

    @Override
    public List<Notification> getOutbox() {
        return store.getNotifications().stream().filter(Notification::isDelivered).toList();
    }

    @Override
    public void retryPending() {
        for (Notification text : store.getNotifications()) {
            if (!text.isDelivered()) deliver(text);
        }
    }
}
