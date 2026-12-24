package com.wisefi.api.grading.pii;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.springframework.stereotype.Component;

@Component
public class InMemoryAiGradingQueue implements AiGradingQueuePort {
	private final Queue<AnonymizedGradingJob> queue = new ConcurrentLinkedQueue<>();

	@Override
	public void enqueue(AnonymizedGradingJob job) {
		queue.add(job);
	}

	public List<AnonymizedGradingJob> snapshot() {
		return List.copyOf(queue);
	}
}
