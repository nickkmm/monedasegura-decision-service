package com.monedasegura.decision.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.monedasegura.decision.transaction.TransactionRepository;
import com.monedasegura.decision.transaction.TransactionSource;
import com.monedasegura.decision.web.ConflictException;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

class RetrainingSchedulingTests {

	private final RetrainingService retraining = mock(RetrainingService.class);

	private final ModelVersionRepository models = mock(ModelVersionRepository.class);

	private final TransactionRepository transactions = mock(TransactionRepository.class);

	@Test
	void retrainsDailyAtTwoInTheMorningColombiaTime() throws Exception {
		Method method = RetrainingScheduling.class.getDeclaredMethod("retrain");
		Scheduled scheduled = method.getAnnotation(Scheduled.class);

		assertThat(scheduled.cron()).isEqualTo("0 0 2 * * *");
		assertThat(scheduled.zone()).isEqualTo("America/Bogota");
	}

	@Test
	void aFailedScheduledRunIsOnlyLogged() {
		when(retraining.run(ModelTrigger.SCHEDULED, null))
			.thenThrow(new ConflictException("A retraining run is already in progress"));

		assertThatNoException().isThrownBy(new RetrainingScheduling(retraining)::retrain);

		verify(retraining).run(ModelTrigger.SCHEDULED, null);
	}

	@Test
	void theBootstrapTrainsOnlyOnAFreshStackWithSeedData() {
		RetrainingBootstrap bootstrap = new RetrainingBootstrap(retraining, models, transactions);
		when(models.count()).thenReturn(0L);
		when(transactions.existsBySource(TransactionSource.SEED_DATASET)).thenReturn(true);
		when(retraining.run(ModelTrigger.SCHEDULED, null)).thenThrow(new IllegalStateException("boom"));

		assertThatNoException().isThrownBy(bootstrap::bootstrap);

		verify(retraining).run(ModelTrigger.SCHEDULED, null);
	}

	@Test
	void theBootstrapSkipsWhenAModelExistsOrThereIsNoSeedData() {
		RetrainingBootstrap bootstrap = new RetrainingBootstrap(retraining, models, transactions);
		when(models.count()).thenReturn(1L);
		when(transactions.existsBySource(TransactionSource.SEED_DATASET)).thenReturn(true);
		bootstrap.bootstrap();

		when(models.count()).thenReturn(0L);
		when(transactions.existsBySource(TransactionSource.SEED_DATASET)).thenReturn(false);
		bootstrap.bootstrap();

		verify(retraining, never()).run(any(), any());
	}

}
