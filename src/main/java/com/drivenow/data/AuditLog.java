package com.drivenow.data;

import com.drivenow.model.User;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** NFR-09: read-only history, appended in the same transaction as the change. */
public final class AuditLog {
    private static final AuditLog INSTANCE = new AuditLog();
    private final List<AuditEntry> entries = new ArrayList<>();
    private int savedCount;

    private AuditLog() { }

    public static AuditLog getInstance() { return INSTANCE; }

    public void log(User user, String action) {
        log(user.getName(), action);
    }

    public void log(String actor, String action) {
        entries.add(new AuditEntry(LocalDateTime.now(), actor, action));
    }

    public List<AuditEntry> getEntries() { return List.copyOf(entries); }

    List<AuditEntry> pending() { return entries.subList(savedCount, entries.size()); }

    void markSaved() { savedCount = entries.size(); }

    void load(AuditEntry entry) {
        entries.add(entry);
        markSaved();
    }
}
