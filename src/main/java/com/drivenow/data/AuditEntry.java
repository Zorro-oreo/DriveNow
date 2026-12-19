package com.drivenow.data;

import java.time.LocalDateTime;

public record AuditEntry(LocalDateTime time, String userName, String action) {
    public LocalDateTime getTime() { return time; }
    public String getUserName() { return userName; }
    public String getAction() { return action; }
}
