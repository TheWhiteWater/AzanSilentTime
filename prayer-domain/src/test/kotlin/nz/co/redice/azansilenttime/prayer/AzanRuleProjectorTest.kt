package nz.co.redice.azansilenttime.prayer

import dev.modekit.core.AbsoluteWindowTrigger
import dev.modekit.core.DndAction
import dev.modekit.core.DndPolicyPreset
import dev.modekit.core.Rule
import dev.modekit.core.RuleId
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class AzanRuleProjectorTest {
    private val projector = AzanRuleProjector()
    private val base = Instant.parse("2026-08-10T10:00:00Z")

    @Test
    fun `new projection creates exactly five ordered stable absolute rules`() {
        val enabled = setOf(Prayer.FAJR, Prayer.MAGHRIB)

        val rules = projector.project(
            existingRules = emptyList(),
            prayerDays = listOf(day(0), day(1)),
            enabledPrayers = enabled,
            now = base.minusSeconds(1),
        )

        assertEquals(
            listOf("azan:fajr", "azan:dhuhr", "azan:asr", "azan:maghrib", "azan:isha"),
            rules.map { it.id.value },
        )
        assertEquals(5, rules.size)
        Prayer.entries.forEachIndexed { index, prayer ->
            val rule = rules[index]
            val occurrence = day(0).occurrences[index]
            assertEquals(prayer in enabled, rule.enabled)
            assertEquals(1, rule.revision)
            assertEquals(base.minusSeconds(1), rule.createdAt)
            assertEquals(rule.createdAt, rule.updatedAt)
            assertEquals(0, rule.priority)
            assertNull(rule.deletedAt)
            assertEquals(DndAction(DndPolicyPreset.ALARMS_ONLY), rule.action)
            assertEquals(
                AbsoluteWindowTrigger(occurrence.prayerAt, occurrence.silentUntil),
                rule.trigger,
            )
        }
    }

    @Test
    fun `projection inside Fajr retains current window and unchanged rules byte for byte`() {
        val initial = projector.project(emptyList(), listOf(day(0), day(1)), Prayer.entries.toSet(), base.minusSeconds(1))

        val repeated = projector.project(
            existingRules = initial,
            prayerDays = listOf(day(1), day(0)),
            enabledPrayers = Prayer.entries.toSet(),
            now = base.plusSeconds(10 * 60L),
        )

        assertEquals(initial, repeated)
        assertEquals(base, (repeated.first().trigger as AbsoluteWindowTrigger).startAt)
    }

    @Test
    fun `at Fajr end only Fajr advances to next day and increments revision`() {
        val initial = projector.project(emptyList(), listOf(day(0), day(1)), Prayer.entries.toSet(), base.minusSeconds(1))
        val fajrEnd = day(0).occurrences.first().silentUntil

        val advanced = projector.project(
            existingRules = initial,
            prayerDays = listOf(day(0), day(1)),
            enabledPrayers = Prayer.entries.toSet(),
            now = fajrEnd,
        )

        assertEquals(2, advanced.first().revision)
        assertEquals(day(1).occurrences.first().prayerAt, (advanced.first().trigger as AbsoluteWindowTrigger).startAt)
        assertEquals(initial.drop(1), advanced.drop(1))
    }

    @Test
    fun `enabled policy and normalized metadata revise only affected stable rules`() {
        val initial = projector.project(emptyList(), listOf(day(0), day(1)), emptySet(), base.minusSeconds(1))
        val drifted = initial.map { rule ->
            if (rule.id == RuleId("azan:asr")) {
                rule.copy(name = "wrong", priority = 9, deletedAt = base.minusSeconds(60))
            } else {
                rule
            }
        }

        val updated = projector.project(
            existingRules = drifted,
            prayerDays = listOf(day(0), day(1)),
            enabledPrayers = setOf(Prayer.FAJR, Prayer.ASR),
            now = base,
        )

        assertEquals(2, updated[0].revision)
        assertEquals(true, updated[0].enabled)
        assertEquals(initial[1], updated[1])
        assertEquals(2, updated[2].revision)
        assertEquals(true, updated[2].enabled)
        assertEquals("Asr", updated[2].name)
        assertEquals(0, updated[2].priority)
        assertNull(updated[2].deletedAt)
        assertEquals(initial.drop(3), updated.drop(3))
    }

    @Test
    fun `input day order cannot change projection`() {
        val forward = projector.project(emptyList(), listOf(day(0), day(1)), Prayer.entries.toSet(), base.minusSeconds(1))
        val reversed = projector.project(emptyList(), listOf(day(1), day(0)), Prayer.entries.toSet(), base.minusSeconds(1))

        assertEquals(forward.map { it.trigger }, reversed.map { it.trigger })
    }

    @Test
    fun `missing invalid duplicate and foreign inputs fail atomically with stable codes`() {
        val missing = assertFailsWith<AzanRuleProjectionException> {
            projector.project(emptyList(), listOf(day(0)), Prayer.entries.toSet(), base.plusSeconds(24 * 60 * 60L))
        }
        assertEquals(AzanRuleProjectionFailureCode.MISSING_PRAYER_OCCURRENCE, missing.code)

        val invalidOccurrence = day(0).copy(
            occurrences = day(0).occurrences.map { occurrence ->
                if (occurrence.prayer == Prayer.ASR) {
                    occurrence.copy(silentUntil = occurrence.prayerAt)
                } else {
                    occurrence
                }
            },
        )
        val invalid = assertFailsWith<AzanRuleProjectionException> {
            projector.project(emptyList(), listOf(invalidOccurrence, day(1)), Prayer.entries.toSet(), base.minusSeconds(1))
        }
        assertEquals(AzanRuleProjectionFailureCode.INVALID_PRAYER_OCCURRENCE, invalid.code)

        val valid = projector.project(emptyList(), listOf(day(0), day(1)), Prayer.entries.toSet(), base.minusSeconds(1))
        val duplicate = assertFailsWith<AzanRuleProjectionException> {
            projector.project(valid + valid.first(), listOf(day(0), day(1)), Prayer.entries.toSet(), base)
        }
        assertEquals(AzanRuleProjectionFailureCode.DUPLICATE_STABLE_RULE, duplicate.code)

        val foreign = assertFailsWith<AzanRuleProjectionException> {
            projector.project(valid + foreignRule(), listOf(day(0), day(1)), Prayer.entries.toSet(), base)
        }
        assertEquals(AzanRuleProjectionFailureCode.FOREIGN_RULE, foreign.code)
    }

    private fun day(offsetDays: Long): PrayerDay {
        val dayStart = base.plusSeconds(offsetDays * 24 * 60 * 60)
        return PrayerDay(
            date = LocalDate.of(2026, 8, 10).plusDays(offsetDays),
            occurrences = Prayer.entries.mapIndexed { index, prayer ->
                val prayerAt = dayStart.plusSeconds(index * 2 * 60 * 60L)
                PrayerOccurrence(prayer, prayerAt, prayerAt.plusSeconds(30 * 60L))
            },
            calculationFingerprint = "fixture-$offsetDays",
        )
    }

    private fun foreignRule(): Rule = Rule(
        id = RuleId("foreign"),
        name = "Foreign",
        enabled = false,
        deletedAt = null,
        trigger = AbsoluteWindowTrigger(base, base.plusSeconds(60)),
        action = DndAction(),
        priority = 0,
        createdAt = base,
        updatedAt = base,
        revision = 1,
    )
}
