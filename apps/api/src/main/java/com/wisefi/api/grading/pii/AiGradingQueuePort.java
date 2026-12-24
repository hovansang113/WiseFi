package com.wisefi.api.grading.pii;

public interface AiGradingQueuePort {
	void enqueue(AnonymizedGradingJob job);
}
