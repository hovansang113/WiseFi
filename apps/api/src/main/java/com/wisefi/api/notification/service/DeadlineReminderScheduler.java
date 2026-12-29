package com.wisefi.api.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DeadlineReminderScheduler {
	private static final Logger LOG = LoggerFactory.getLogger(DeadlineReminderScheduler.class);

	private final DeadlineReminderService reminderService;

	public DeadlineReminderScheduler(DeadlineReminderService reminderService) {
		this.reminderService = reminderService;
	}

	@Scheduled(cron = "${wisefi.notifications.deadline-cron:0 0 * * * *}")
	public void runHourlyDeadlineReminderScan() {
		try {
			int created = reminderService.scanAndSendUpcomingDeadlineReminders();
			if (created > 0) {
				LOG.info("Dispatched {} upcoming deadline reminder notifications.", created);
			}
		} catch (RuntimeException failure) {
			LOG.warn("Deadline reminder scan encountered an error ({})", failure.getClass().getSimpleName());
		}
	}
}
