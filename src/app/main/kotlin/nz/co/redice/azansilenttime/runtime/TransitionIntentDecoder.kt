package nz.co.redice.azansilenttime.runtime

import android.content.Intent
import dev.modekit.core.RuleId
import dev.modekit.core.Transition
import dev.modekit.core.TransitionId
import dev.modekit.core.TransitionKind
import dev.modekit.core.TriggerSource
import dev.modekit.schedule.android.TransitionAlarmContract
import java.time.Instant

object TransitionIntentDecoder {
    fun decode(intent: Intent?, observedAt: Instant): Transition? {
        if (intent?.action != TransitionAlarmContract.ACTION) return null
        if (
            intent.getIntExtra(TransitionAlarmContract.EXTRA_SCHEMA_VERSION, -1) !=
            TransitionAlarmContract.SCHEMA_VERSION
        ) {
            return null
        }
        val transitionId = intent.getStringExtra(TransitionAlarmContract.EXTRA_TRANSITION_ID)
            ?.takeIf(String::isNotBlank)
            ?: return null
        val ruleId = intent.getStringExtra(TransitionAlarmContract.EXTRA_RULE_ID)
            ?.takeIf(String::isNotBlank)
            ?: return null
        val ruleRevision = intent.getLongExtra(TransitionAlarmContract.EXTRA_RULE_REVISION, -1L)
            .takeIf { it > 0L }
            ?: return null
        val kind = intent.getStringExtra(TransitionAlarmContract.EXTRA_KIND)?.let { encoded ->
            runCatching { TransitionKind.valueOf(encoded) }.getOrNull()
        } ?: return null
        val epochSecond = intent.getLongExtra(
            TransitionAlarmContract.EXTRA_EFFECTIVE_EPOCH_SECOND,
            Long.MIN_VALUE,
        )
        if (epochSecond == Long.MIN_VALUE) return null
        val nano = intent.getIntExtra(TransitionAlarmContract.EXTRA_EFFECTIVE_NANO, -1)
        if (nano !in 0..999_999_999) return null
        val effectiveAt = runCatching { Instant.ofEpochSecond(epochSecond, nano.toLong()) }
            .getOrNull()
            ?: return null
        return Transition(
            id = TransitionId(transitionId),
            ruleId = RuleId(ruleId),
            ruleRevision = ruleRevision,
            kind = kind,
            effectiveAt = effectiveAt,
            observedAt = observedAt,
            source = TriggerSource.SCHEDULE,
        )
    }
}
