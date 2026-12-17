package com.foodfly.scheduler;

import com.foodfly.service.ScheduledOrderService;
import com.foodfly.service.SmartAssignmentService;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Background Quarkus scheduler for executing due scheduled orders and expiring timed-out delivery offers.
 */
@ApplicationScoped
public class ScheduledOrderScheduler {

    @Inject
    ScheduledOrderService scheduledOrderService;

    @Inject
    SmartAssignmentService smartAssignmentService;

    @Scheduled(every = "30s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void runPeriodicJobs() {
        scheduledOrderService.processDueScheduledOrders();
        smartAssignmentService.processExpiredAssignmentsAndReassign();
    }
}
