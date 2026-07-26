package com.journey.airlinejourney.infrastructure.persistence;

import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

/**
 * No-op {@link org.springframework.transaction.PlatformTransactionManager} for the {@code inmemory}
 * profile, where there is no datasource and therefore no JPA transaction manager.
 *
 * <p>It binds no real resource — the in-memory repositories are plain maps with no rollback support —
 * but it still drives the standard transaction-synchronization lifecycle. That keeps two things
 * working without any profile awareness leaking into application/domain code:
 * <ul>
 *   <li>{@code @Transactional} methods (e.g. {@code JourneyEventProcessingService}) resolve a
 *       transaction manager instead of failing at invocation time;</li>
 *   <li>{@code @TransactionalEventListener(AFTER_COMMIT)} callbacks fire, because {@link #doCommit}
 *       triggers the registered after-commit synchronizations just like a real manager.</li>
 * </ul>
 */
public class ResourcelessTransactionManager extends AbstractPlatformTransactionManager {

	private static final Object TRANSACTION = new Object();

	public ResourcelessTransactionManager() {
		// Fire synchronizations (including AFTER_COMMIT) whether or not a real transaction is active.
		setTransactionSynchronization(SYNCHRONIZATION_ALWAYS);
	}

	@Override
	protected Object doGetTransaction() {
		return TRANSACTION;
	}

	@Override
	protected void doBegin(Object transaction, TransactionDefinition definition) {
		// No resource to bind.
	}

	@Override
	protected void doCommit(DefaultTransactionStatus status) {
		// Nothing to commit; after-commit synchronizations are triggered by the base class.
	}

	@Override
	protected void doRollback(DefaultTransactionStatus status) {
		// Nothing to roll back.
	}
}
