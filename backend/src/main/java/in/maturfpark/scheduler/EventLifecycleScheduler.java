package in.maturfpark.scheduler;

import in.maturfpark.service.EventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Expires published events once their display window ends. Runs shortly after
 * midnight IST so banners/announcements/booking notices and tournament slot
 * holds disappear automatically without any admin action.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventLifecycleScheduler {

	private final EventService eventService;

	@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
	public void expireOverdueEvents() {
		int expired = eventService.expireOverdue();
		if (expired > 0) {
			log.info("Expired {} event(s) past their display window", expired);
		}
	}
}
