package com.monedasegura.decision.feature;

import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.stereotype.Component;

/**
 * The state of the Redis online feature store, as this instance last saw it.
 */
@Component
public class OnlineStoreStatus {

	public enum Status {

		AVAILABLE, REBUILDING, UNAVAILABLE

	}

	private volatile boolean unreachable;

	private final AtomicBoolean rebuilding = new AtomicBoolean();

	/**
	 * {@code UNAVAILABLE} when the most recent Redis command failed to connect or timed out; otherwise
	 * {@code REBUILDING} while this instance rebuilds the store; otherwise {@code AVAILABLE}.
	 */
	public Status status() {
		if (unreachable) {
			return Status.UNAVAILABLE;
		}
		return rebuilding.get() ? Status.REBUILDING : Status.AVAILABLE;
	}

	void succeeded() {
		unreachable = false;
	}

	void failed(RuntimeException ex) {
		unreachable = ex instanceof DataAccessResourceFailureException || ex instanceof QueryTimeoutException;
	}

	/** Whether this call started the one rebuild this instance may run. */
	boolean startRebuild() {
		return rebuilding.compareAndSet(false, true);
	}

	void rebuildFinished() {
		rebuilding.set(false);
	}

	boolean isRebuilding() {
		return rebuilding.get();
	}

}
