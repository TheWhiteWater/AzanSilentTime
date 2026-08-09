package nz.co.redice.azansilenttime.prayer

import dev.modekit.core.AbsoluteWindowTrigger
import dev.modekit.core.DndAction
import dev.modekit.core.Rule
import dev.modekit.core.RuleId
import java.time.Instant

enum class AzanRuleProjectionFailureCode {
    MISSING_PRAYER_OCCURRENCE,
    INVALID_PRAYER_OCCURRENCE,
    DUPLICATE_STABLE_RULE,
    FOREIGN_RULE,
}

class AzanRuleProjectionException(
    val code: AzanRuleProjectionFailureCode,
    message: String,
) : IllegalArgumentException(message)

class AzanRuleProjector {
    fun project(
        existingRules: List<Rule>,
        prayerDays: List<PrayerDay>,
        enabledPrayers: Set<Prayer>,
        now: Instant,
    ): List<Rule> {
        validateExistingRules(existingRules)
        val occurrences = prayerDays
            .flatMap(PrayerDay::occurrences)
            .onEach(::validateOccurrence)
        val selectedByPrayer = Prayer.entries.associateWith { prayer ->
            occurrences
                .asSequence()
                .filter { it.prayer == prayer && it.silentUntil.isAfter(now) }
                .minByOrNull(PrayerOccurrence::prayerAt)
                ?: throw AzanRuleProjectionException(
                    AzanRuleProjectionFailureCode.MISSING_PRAYER_OCCURRENCE,
                    "No current or future occurrence for ${prayer.name}",
                )
        }
        val existingById = existingRules.associateBy(Rule::id)

        return Prayer.entries.map { prayer ->
            val identity = STABLE_IDENTITIES.getValue(prayer)
            val existing = existingById[identity.id]
            val occurrence = selectedByPrayer.getValue(prayer)
            if (existing == null) {
                createRule(identity, occurrence, prayer in enabledPrayers, now)
            } else {
                normalizeRule(existing, identity, occurrence, prayer in enabledPrayers, now)
            }
        }
    }

    private fun validateExistingRules(existingRules: List<Rule>) {
        val foreign = existingRules.firstOrNull { it.id !in ACCEPTED_IDS }
        if (foreign != null) {
            throw AzanRuleProjectionException(
                AzanRuleProjectionFailureCode.FOREIGN_RULE,
                "Unexpected Azan runtime rule ${foreign.id.value}",
            )
        }
        if (existingRules.map(Rule::id).distinct().size != existingRules.size) {
            throw AzanRuleProjectionException(
                AzanRuleProjectionFailureCode.DUPLICATE_STABLE_RULE,
                "Azan stable rule IDs must be unique",
            )
        }
    }

    private fun validateOccurrence(occurrence: PrayerOccurrence) {
        if (!occurrence.silentUntil.isAfter(occurrence.prayerAt)) {
            throw AzanRuleProjectionException(
                AzanRuleProjectionFailureCode.INVALID_PRAYER_OCCURRENCE,
                "${occurrence.prayer.name} silent window must end after its prayer time",
            )
        }
    }

    private fun createRule(
        identity: StableRuleIdentity,
        occurrence: PrayerOccurrence,
        enabled: Boolean,
        now: Instant,
    ): Rule = Rule(
        id = identity.id,
        name = identity.name,
        enabled = enabled,
        deletedAt = null,
        trigger = occurrence.toTrigger(),
        action = DndAction(),
        priority = RULE_PRIORITY,
        createdAt = now,
        updatedAt = now,
        revision = INITIAL_REVISION,
    )

    private fun normalizeRule(
        existing: Rule,
        identity: StableRuleIdentity,
        occurrence: PrayerOccurrence,
        enabled: Boolean,
        now: Instant,
    ): Rule {
        val normalized = existing.copy(
            name = identity.name,
            enabled = enabled,
            deletedAt = null,
            trigger = occurrence.toTrigger(),
            action = DndAction(),
            priority = RULE_PRIORITY,
        )
        return if (normalized == existing) {
            existing
        } else {
            normalized.copy(
                updatedAt = now,
                revision = existing.revision + 1,
            )
        }
    }

    private fun PrayerOccurrence.toTrigger(): AbsoluteWindowTrigger =
        AbsoluteWindowTrigger(startAt = prayerAt, endAt = silentUntil)

    private data class StableRuleIdentity(
        val id: RuleId,
        val name: String,
    )

    private companion object {
        const val INITIAL_REVISION = 1L
        const val RULE_PRIORITY = 0

        val STABLE_IDENTITIES: Map<Prayer, StableRuleIdentity> = linkedMapOf(
            Prayer.FAJR to StableRuleIdentity(RuleId("azan:fajr"), "Fajr"),
            Prayer.DHUHR to StableRuleIdentity(RuleId("azan:dhuhr"), "Dhuhr"),
            Prayer.ASR to StableRuleIdentity(RuleId("azan:asr"), "Asr"),
            Prayer.MAGHRIB to StableRuleIdentity(RuleId("azan:maghrib"), "Maghrib"),
            Prayer.ISHA to StableRuleIdentity(RuleId("azan:isha"), "Isha"),
        )
        val ACCEPTED_IDS: Set<RuleId> = STABLE_IDENTITIES.values.mapTo(linkedSetOf(), StableRuleIdentity::id)
    }
}
