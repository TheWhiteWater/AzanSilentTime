package nz.co.redice.azansilenttime.runtime

import android.content.Intent
import dev.modekit.core.RuleId
import dev.modekit.core.TransitionId
import dev.modekit.core.TransitionKind
import dev.modekit.core.TriggerSource
import dev.modekit.schedule.android.TransitionAlarmContract
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class TransitionIntentDecoderTest {
    @Test
    fun `exact ModeKit v1 payload decodes with host observation time`() {
        val observedAt = Instant.parse("2026-08-09T08:00:05Z")

        val transition = TransitionIntentDecoder.decode(validIntent(), observedAt)

        assertEquals(TransitionId("transition-1"), transition?.id)
        assertEquals(RuleId("azan:fajr"), transition?.ruleId)
        assertEquals(4L, transition?.ruleRevision)
        assertEquals(TransitionKind.ENTER, transition?.kind)
        assertEquals(Instant.ofEpochSecond(1_786_200_000L, 123), transition?.effectiveAt)
        assertEquals(observedAt, transition?.observedAt)
        assertEquals(TriggerSource.SCHEDULE, transition?.source)
    }

    @Test
    fun `null wrong action and wrong schema are rejected`() {
        assertNull(TransitionIntentDecoder.decode(null, Instant.EPOCH))
        assertNull(TransitionIntentDecoder.decode(validIntent().setAction("other"), Instant.EPOCH))
        assertNull(
            TransitionIntentDecoder.decode(
                validIntent().putExtra(TransitionAlarmContract.EXTRA_SCHEMA_VERSION, 2),
                Instant.EPOCH,
            ),
        )
    }

    @Test
    fun `blank identities nonpositive revision and unknown kind are rejected`() {
        assertNull(
            TransitionIntentDecoder.decode(
                validIntent().putExtra(TransitionAlarmContract.EXTRA_TRANSITION_ID, " "),
                Instant.EPOCH,
            ),
        )
        assertNull(
            TransitionIntentDecoder.decode(
                validIntent().putExtra(TransitionAlarmContract.EXTRA_RULE_ID, ""),
                Instant.EPOCH,
            ),
        )
        assertNull(
            TransitionIntentDecoder.decode(
                validIntent().putExtra(TransitionAlarmContract.EXTRA_RULE_REVISION, 0L),
                Instant.EPOCH,
            ),
        )
        assertNull(
            TransitionIntentDecoder.decode(
                validIntent().putExtra(TransitionAlarmContract.EXTRA_KIND, "enter"),
                Instant.EPOCH,
            ),
        )
    }

    @Test
    fun `missing epoch and out of range nanos are rejected without throwing`() {
        val missingEpoch = validIntent().apply {
            removeExtra(TransitionAlarmContract.EXTRA_EFFECTIVE_EPOCH_SECOND)
        }
        assertNull(TransitionIntentDecoder.decode(missingEpoch, Instant.EPOCH))
        assertNull(
            TransitionIntentDecoder.decode(
                validIntent().putExtra(TransitionAlarmContract.EXTRA_EFFECTIVE_NANO, -1),
                Instant.EPOCH,
            ),
        )
        assertNull(
            TransitionIntentDecoder.decode(
                validIntent().putExtra(TransitionAlarmContract.EXTRA_EFFECTIVE_NANO, 1_000_000_000),
                Instant.EPOCH,
            ),
        )
    }

    private fun validIntent(): Intent = Intent(TransitionAlarmContract.ACTION)
        .putExtra(TransitionAlarmContract.EXTRA_SCHEMA_VERSION, TransitionAlarmContract.SCHEMA_VERSION)
        .putExtra(TransitionAlarmContract.EXTRA_TRANSITION_ID, "transition-1")
        .putExtra(TransitionAlarmContract.EXTRA_RULE_ID, "azan:fajr")
        .putExtra(TransitionAlarmContract.EXTRA_RULE_REVISION, 4L)
        .putExtra(TransitionAlarmContract.EXTRA_KIND, TransitionKind.ENTER.name)
        .putExtra(TransitionAlarmContract.EXTRA_EFFECTIVE_EPOCH_SECOND, 1_786_200_000L)
        .putExtra(TransitionAlarmContract.EXTRA_EFFECTIVE_NANO, 123)
}
