package com.example

import com.example.audio.SpeechFuzzyMatcher
import com.example.model.CreatureJournalRepository
import com.example.model.EcosystemCreatureKind
import com.example.model.EvolutionKeystoneConfig
import com.example.model.JournalPageContent
import com.example.model.PageFlipPhysics
import com.example.model.SpeciesId
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class CreatureJournalTest {

    @Before
    fun setUp() {
        CreatureJournalRepository.resetUnlocked()
    }

    @After
    fun tearDown() {
        CreatureJournalRepository.resetUnlocked()
    }

    @Test
    fun creaturesJson_containsAll39CreaturesVariantsAndPlantsWithDefaultsLockedExceptStarter() {
        val assetFile = listOf(
            File("app/src/main/assets/creatures.json"),
            File("src/main/assets/creatures.json"),
        ).firstOrNull { it.exists() }
        assertNotNull("creatures.json must exist", assetFile)

        val entries = CreatureJournalRepository.parseJson(assetFile!!.readText(Charsets.UTF_8))
        assertEquals(39, entries.size)
        assertEquals(39, entries.map { it.id }.toSet().size)
        assertEquals(CreatureJournalRepository.defaultEntries.map { it.id }, entries.map { it.id })

        val frog = entries.first { it.id == "frog_green" }
        assertTrue("Starter frog_green should start unlocked", frog.unlocked)
        assertEquals(38, entries.count { !it.unlocked })

        // Verify essential bugs, frog variants, wildlife, and plants are all registered
        val requiredIds = setOf(
            "frog_green", "frog_yellow_tree", "frog_red_mad", "toad_purple_giant",
            "caterpillar", "golden_butterfly", "honey_bee", "ladybug",
            "dragonfly", "firefly", "ant", "snail", "spider",
            "koi_carp", "baby_turtle", "sparrow", "skylark", "woodpecker",
            "owl", "parrot", "eagle", "squirrel", "white_rabbit",
            "kitten", "puppy", "field_mouse", "chameleon", "snake",
            "wild_boar", "beaver", "tiger_leopard", "forest_bear", "giraffe",
            "monkey", "elephant", "rhino",
            "mushroom_knowledge", "mushroom_shelf", "support_vine",
        )
        assertEquals(requiredIds, entries.map { it.id }.toSet())

        entries.forEach { entry ->
            assertTrue("Valid tape color for ${entry.id}", CreatureJournalRepository.isValidHexColor(entry.tapeColor))
            assertTrue(
                "rotateDeg within range for ${entry.id}",
                entry.rotateDeg in CreatureJournalRepository.MIN_ROTATE_DEG..CreatureJournalRepository.MAX_ROTATE_DEG,
            )
            // Every journal entry has a Parrot speech profile ready for tap-name practice
            val match = SpeechFuzzyMatcher.matchEntrySpeech(
                spokenCandidates = listOf(entry.name),
                entryId = entry.id,
                displayName = entry.name,
                linkedSpecies = entry.linkedSpeciesId(),
            )
            assertTrue("Speech profile should match exact name for ${entry.id} (score=${match.score})", match.matched && match.score >= 0.9f)
        }
    }

    @Test
    fun repository_unlocksAutomaticallyOnBugsWildlifeVariantsAndPlantsAppearance() {
        assertTrue(CreatureJournalRepository.isUnlocked("frog_green"))
        assertFalse(CreatureJournalRepository.isUnlocked("frog_yellow_tree"))
        assertFalse(CreatureJournalRepository.isUnlocked("toad_purple_giant"))
        assertFalse(CreatureJournalRepository.isUnlocked("ladybug"))
        assertFalse(CreatureJournalRepository.isUnlocked("caterpillar"))
        assertFalse(CreatureJournalRepository.isUnlocked("elephant"))
        assertFalse(CreatureJournalRepository.isUnlocked("mushroom_knowledge"))
        assertFalse(CreatureJournalRepository.isUnlocked("support_vine"))

        // Bug, species & flora appearances across levels
        assertEquals("ladybug", CreatureJournalRepository.unlockCreatureBySpecies(SpeciesId.LADYBUG))
        assertEquals("caterpillar", CreatureJournalRepository.unlockCreatureBySpecies(SpeciesId.CATERPILLAR))
        assertEquals("dragonfly", CreatureJournalRepository.unlockCreatureBySpecies(SpeciesId.DRAGONFLY))
        assertEquals("honey_bee", CreatureJournalRepository.unlockCreatureBySpecies(SpeciesId.HONEY_BEE))
        assertEquals("ant", CreatureJournalRepository.unlockCreatureBySpecies(SpeciesId.ANTS))
        assertEquals("mushroom_knowledge", CreatureJournalRepository.unlockCreatureBySpecies(SpeciesId.KNOWLEDGE_MUSHROOM))
        assertEquals("support_vine", CreatureJournalRepository.unlockCreatureBySpecies(SpeciesId.SUPPORT_VINE))
        assertNull("Knowledge tree itself is shown on Page 1 rather than a creature entry", CreatureJournalRepository.unlockCreatureBySpecies(SpeciesId.KNOWLEDGE_TREE))

        // Distinct color-tinted frog variants map to distinct journal pages
        assertEquals("frog_yellow_tree", CreatureJournalRepository.canonicalIdForFrogVariant(com.example.model.FrogVariant.YELLOW_TREE))
        assertEquals("frog_red_mad", CreatureJournalRepository.canonicalIdForFrogVariant(com.example.model.FrogVariant.RED_MAD))
        assertEquals("toad_purple_giant", CreatureJournalRepository.canonicalIdForFrogVariant(com.example.model.FrogVariant.PURPLE_GIANT_TOAD))

        // Ecosystem creature appearances across levels
        assertEquals("eagle", CreatureJournalRepository.unlockCreatureByEcosystemKind(EcosystemCreatureKind.EAGLE))
        assertEquals("elephant", CreatureJournalRepository.unlockCreatureByEcosystemKind(EcosystemCreatureKind.FOREST_ELEPHANT))
        assertEquals("rhino", CreatureJournalRepository.unlockCreatureByEcosystemKind(EcosystemCreatureKind.RHINO))
        assertEquals("wild_boar", CreatureJournalRepository.unlockCreatureByEcosystemKind(EcosystemCreatureKind.WILD_BOAR))

        assertTrue(CreatureJournalRepository.isUnlocked("ladybug"))
        assertTrue(CreatureJournalRepository.isUnlocked("caterpillar"))
        assertTrue(CreatureJournalRepository.isUnlocked("dragonfly"))
        assertTrue(CreatureJournalRepository.isUnlocked("honey_bee"))
        assertTrue(CreatureJournalRepository.isUnlocked("ant"))
        assertTrue(CreatureJournalRepository.isUnlocked("mushroom_knowledge"))
        assertTrue(CreatureJournalRepository.isUnlocked("support_vine"))
        assertTrue(CreatureJournalRepository.isUnlocked("eagle"))
        assertTrue(CreatureJournalRepository.isUnlocked("elephant"))
        assertTrue(CreatureJournalRepository.isUnlocked("rhino"))
        assertTrue(CreatureJournalRepository.isUnlocked("wild_boar"))

        // Applying unlocked state onto default entries marks exactly those unlocked
        val updated = CreatureJournalRepository.applyUnlockedState(
            CreatureJournalRepository.defaultEntries,
            CreatureJournalRepository.unlockedCreatureIds.value,
        )
        assertTrue(updated.first { it.id == "ladybug" }.unlocked)
        assertTrue(updated.first { it.id == "elephant" }.unlocked)
        assertTrue(updated.first { it.id == "mushroom_knowledge" }.unlocked)
        assertFalse(updated.first { it.id == "giraffe" }.unlocked)
    }

    @Test
    fun repository_unlocksAutomaticallyOnTypedCreatureNamesAndKeystones() {
        // Typed words from taming panel / keystone / Vietnamese accented or non-accented input
        assertEquals("squirrel", CreatureJournalRepository.unlockCreatureByTypedWord("SÓC"))
        assertEquals("woodpecker", CreatureJournalRepository.unlockCreatureByTypedWord("GÕ KIẾN"))
        assertEquals("ladybug", CreatureJournalRepository.unlockCreatureByTypedWord("Bọ rùa"))
        assertEquals("spider", CreatureJournalRepository.unlockCreatureByTypedWord("NHỆN"))
        assertEquals("monkey", CreatureJournalRepository.unlockCreatureByTypedWord("KHỈ"))
        assertEquals("giraffe", CreatureJournalRepository.unlockCreatureByTypedWord("HƯƠU"))
        assertEquals("sparrow", CreatureJournalRepository.unlockCreatureByTypedWord("CHIM"))
        assertEquals("baby_turtle", CreatureJournalRepository.unlockCreatureByTypedWord("RÙA"))
        assertEquals("dragonfly", CreatureJournalRepository.unlockCreatureByTypedWord("Chuon chuon"))
        assertEquals("frog_yellow_tree", CreatureJournalRepository.unlockCreatureByTypedWord("Nhái vàng"))
        assertEquals("frog_red_mad", CreatureJournalRepository.unlockCreatureByTypedWord("Ếch điên"))
        assertEquals("toad_purple_giant", CreatureJournalRepository.unlockCreatureByTypedWord("Cóc đại"))
        assertEquals("support_vine", CreatureJournalRepository.unlockCreatureByTypedWord("Cây leo"))
        assertEquals("rhino", CreatureJournalRepository.unlockCreatureByTypedWord("Tê giác"))

        assertTrue(CreatureJournalRepository.isUnlocked("squirrel"))
        assertTrue(CreatureJournalRepository.isUnlocked("woodpecker"))
        assertTrue(CreatureJournalRepository.isUnlocked("ladybug"))
        assertTrue(CreatureJournalRepository.isUnlocked("spider"))
        assertTrue(CreatureJournalRepository.isUnlocked("monkey"))
        assertTrue(CreatureJournalRepository.isUnlocked("giraffe"))
        assertTrue(CreatureJournalRepository.isUnlocked("sparrow"))
        assertTrue(CreatureJournalRepository.isUnlocked("baby_turtle"))
        assertTrue(CreatureJournalRepository.isUnlocked("dragonfly"))
        assertTrue(CreatureJournalRepository.isUnlocked("frog_yellow_tree"))
        assertTrue(CreatureJournalRepository.isUnlocked("frog_red_mad"))
        assertTrue(CreatureJournalRepository.isUnlocked("toad_purple_giant"))
        assertTrue(CreatureJournalRepository.isUnlocked("support_vine"))

        // Every evolution keystone resolves cleanly to a valid canonical creature ID
        EvolutionKeystoneConfig.milestones.forEach { milestone ->
            val notebookId = milestone.notebookCreatureId
            assertNotNull("Keystone ${milestone.creatureId} must declare notebookCreatureId", notebookId)
            assertNotNull(
                "Keystone $notebookId must resolve to a valid creature entry",
                CreatureJournalRepository.resolveCanonicalEntryId(notebookId!!),
            )
            assertNotNull(
                "Keystone word ${milestone.displayName} must map to a valid creature entry",
                CreatureJournalRepository.canonicalIdForTypedWord(milestone.displayName),
            )
        }
    }

    @Test
    fun buildJournalSpreads_alwaysMaintainsEvenPagePairsForBothEvenAndOddCounts() {
        val all39 = CreatureJournalRepository.defaultEntries
        val spreads39 = PageFlipPhysics.buildJournalSpreads(all39)
        // Spread 0 (cover + Knowledge Tree panorama) + 20 entry spreads (last spread right = blank WaitingDiscovery) = 21 spreads
        assertEquals(21, spreads39.size)
        assertTrue(spreads39.last().left is JournalPageContent.Creature)
        assertTrue(
            "Odd entry count must pad trailing right page with blank decorative WaitingDiscovery",
            spreads39.last().right is JournalPageContent.WaitingDiscovery,
        )

        val even38 = all39.take(38)
        val spreads38 = PageFlipPhysics.buildJournalSpreads(even38)
        // Spread 0 (cover) + 19 entry spreads = 20 spreads
        assertEquals(20, spreads38.size)
        assertTrue(spreads38.last().left is JournalPageContent.Creature)
        assertTrue(spreads38.last().right is JournalPageContent.Creature)
    }
}
