package com.college.lostfound.service;

import com.college.lostfound.entity.ActivityLog;
import com.college.lostfound.repository.ActivityLogRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Append-only audit trail for administrative actions. */
@Service
public class ActivityLogService {

    private final ActivityLogRepository activityLogs;

    public ActivityLogService(ActivityLogRepository activityLogs) {
        this.activityLogs = activityLogs;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void log(
            Long adminUserId,
            String actionType,
            String entityType,
            Object entityId,
            String description) {
        ActivityLog entry = new ActivityLog();
        entry.setAdminUserId(adminUserId);
        entry.setActionType(actionType);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId == null ? "" : String.valueOf(entityId));
        entry.setDescription(description == null ? "" : description);
        activityLogs.saveAndFlush(entry);
    }
}
