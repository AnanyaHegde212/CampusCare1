package com.campuscare.service;

import com.campuscare.model.Priority;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class Fast2SmsNotificationServiceImpl implements NotificationService {

    private static final Logger logger = LoggerFactory.getLogger(Fast2SmsNotificationServiceImpl.class);

    @Value("${app.sms.enabled:false}")
    private boolean smsEnabled;

    @Async
    @Override
    public void notifyStudent(String phone, String message) {
        sendSms(phone, message);
    }

    @Async
    @Override
    public void notifyAdmin(String departmentPhone, String message) {
        sendSms(departmentPhone, message);
    }

    @Async
    @Override
    public void sendEscalationSms(String phone, Long ticketId, String title, Priority priority) {
        String alertMessage = "[URGENT ESCALATION] Ticket #" + ticketId + " (" + title
                + ") breached SLA deadline and escalated to " + priority + " priority. Immediate action required.";
        sendSms(phone, alertMessage);
    }

    /**
     * The supplied project only contains a mock SMS adapter. Enabling it prints a
     * deliberately redacted log entry; it does not contact Fast2SMS or any provider.
     */
    private void sendSms(String phone, String message) {
        if (!smsEnabled || phone == null || phone.isBlank()) {
            return;
        }
        logger.info("[MOCK SMS] Notification queued for a configured recipient; message body omitted. Configure a real provider before enabling production SMS.");
    }
}
