package com.example

import com.example.model.CreatureBehaviorState
import com.example.model.EcosystemCreatureKind
import com.example.model.spritesheet.AnimalSpriteClipSpec
import com.example.model.spritesheet.AnimalSpriteManifest
import com.example.model.spritesheet.AnimalSpriteManifestLoader
import com.example.model.spritesheet.EcosystemManifestSpriteResolver
import com.example.model.spritesheet.SpriteDstRect
import com.example.model.spritesheet.SpritePivot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class AnimalSpriteManifestTest {

    @Before
    fun setUp() {
        AnimalSpriteManifestLoader.clearCache()
    }

    @After
    fun tearDown() {
        AnimalSpriteManifestLoader.clearCache()
    }

    private fun resolveWorkspaceAssetFile(resolvedAndroidAssetPath: String): File? {
        val candidates = listOf(
            File("app/src/main/assets/$resolvedAndroidAssetPath"),
            File("src/main/assets/$resolvedAndroidAssetPath"),
            File("public/assets/$resolvedAndroidAssetPath"),
            File("../public/assets/$resolvedAndroidAssetPath"),
        )
        return candidates.firstOrNull { it.exists() && it.isFile }
    }

    @Test
    fun realAnimalsManifestJson_isValidAndAllReferencedSheetsExistOnDisk() {
        val manifestFile = listOf(
            File("app/src/main/assets/${AnimalSpriteManifestLoader.DEFAULT_MANIFEST_PATH}"),
            File("src/main/assets/${AnimalSpriteManifestLoader.DEFAULT_MANIFEST_PATH}"),
        ).firstOrNull { it.exists() && it.isFile }

        assertNotNull("animals_manifest.json must exist in app/src/main/assets/animals/", manifestFile)

        val manifest = AnimalSpriteManifestLoader.parseJson(manifestFile!!.readText(Charsets.UTF_8))
        assertEquals(1, manifest.schemaVersion)
        assertEquals(SpritePivot.BOTTOM_CENTER, manifest.defaultPivot)

        val expectedAnimals = setOf(
            "frog_green",
            "sparrow",
            "wild_boar",
            "squirrel",
            "woodpecker",
            "elephant",
            "beaver",
            "rhino",
        )
        assertEquals(expectedAnimals, manifest.animals.keys)

        manifest.animals.forEach { (animalId, entry) ->
            assertTrue("Animal $animalId must declare at least 1 state", entry.states.isNotEmpty())
            entry.states.forEach { (stateKey, clip) ->
                assertTrue("$animalId.$stateKey frameWidth > 0", clip.frameWidth > 0)
                assertTrue("$animalId.$stateKey frameHeight > 0", clip.frameHeight > 0)
                assertTrue("$animalId.$stateKey frameCount > 0", clip.frameCount > 0)
                assertTrue("$animalId.$stateKey fps > 0", clip.fps > 0f)
                assertEquals("$animalId.$stateKey pivot bottom-center", SpritePivot.BOTTOM_CENTER, clip.pivot)

                val assetRelPath = clip.resolveAndroidAssetPath()
                val sheetFile = resolveWorkspaceAssetFile(assetRelPath)
                assertNotNull(
                    "Referenced spritesheet for $animalId.$stateKey ($assetRelPath) must exist on disk",
                    sheetFile,
                )
            }
        }

        data class ExpectedNewClip(
            val animalId: String,
            val state: String,
            val sheet: String,
            val frameCount: Int,
        )
        val expectedNewClips = listOf(
            ExpectedNewClip("wild_boar", "walk_rear34", "wild_boar/walk_rear34.png", 12),
            ExpectedNewClip("elephant", "walk", "elephant/walk.png", 13),
            ExpectedNewClip("elephant", "walk_rear34", "elephant/walk_rear34.png", 13),
            ExpectedNewClip("beaver", "walk", "beaver/walk.png", 11),
            ExpectedNewClip("rhino", "walk", "rhino/walk.png", 14),
            ExpectedNewClip("rhino", "walk_rear34", "rhino/walk_rear34.png", 14),
        )
        expectedNewClips.forEach { expected ->
            val clip = manifest.clip(expected.animalId, expected.state, fallbackState = null)
            assertNotNull("Clip ${expected.animalId}.${expected.state} must exist", clip)
            clip!!
            assertFalse("${expected.animalId}.${expected.state} must face left natively", clip.facingRight)
            assertEquals(expected.sheet, clip.sheet)
            assertEquals(160, clip.frameWidth)
            assertEquals(160, clip.frameHeight)
            assertEquals(expected.frameCount, clip.frameCount)
            assertNotNull(
                "Renamed sheet ${expected.sheet} must exist on disk",
                resolveWorkspaceAssetFile(clip.resolveAndroidAssetPath()),
            )
        }

        // Beaver headPitchDownDeg aligns front & hind paws on the meadow grass plane (10..15 deg)
        val beaverWalk = manifest.clip("beaver", "walk", fallbackState = null)!!
        val beaverIdle = manifest.clip("beaver", "idle", fallbackState = null)!!
        assertEquals(13f, beaverWalk.headPitchDownDeg, 0.001f)
        assertEquals(13f, beaverIdle.headPitchDownDeg, 0.001f)
        assertTrue(beaverWalk.effectiveHeadPitchDownDeg in 10f..15f)
        assertEquals(-13f, beaverWalk.nativeRotationDeg(), 0.001f)

        val rightFacingPitched = beaverWalk.copy(facingRight = true)
        assertEquals(13f, rightFacingPitched.nativeRotationDeg(), 0.001f)

        val nanPitched = beaverWalk.copy(headPitchDownDeg = Float.NaN)
        assertEquals(0f, nanPitched.effectiveHeadPitchDownDeg, 0.001f)
        assertEquals(0f, nanPitched.nativeRotationDeg(), 0.001f)

        val clampedPitched = beaverWalk.copy(headPitchDownDeg = 120f)
        assertEquals(45f, clampedPitched.effectiveHeadPitchDownDeg, 0.001f)
    }

    @Test
    fun parseHorizontalStripDefaults_assignsSingleRowAndBottomCenterPivot() {
        val json = """
            {
              "schemaVersion": 1,
              "defaultPivot": { "x": 0.5, "y": 1.0 },
              "animals": {
                "white_rabbit": {
                  "displayName": "Thỏ trắng",
                  "facingRight": true,
                  "states": {
                    "hop": {
                      "sheet": "white_rabbit/hop.webp",
                      "frameWidth": 256,
                      "frameHeight": 256,
                      "frameCount": 8,
                      "fps": 14
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val manifest = AnimalSpriteManifestLoader.parseJson(json)
        val clip = manifest.clip("white_rabbit", "hop")
        assertNotNull(clip)
        clip!!

        assertEquals(8, clip.columns)
        assertEquals(1, clip.rows)
        assertEquals(0, clip.startFrame)
        assertEquals(7, clip.endFrame)
        assertEquals(14f, clip.fps, 0.001f)
        assertTrue(clip.loop)
        assertEquals(SpritePivot.BOTTOM_CENTER, clip.pivot)
        assertEquals("animals/white_rabbit/hop.webp", clip.resolveAndroidAssetPath())
    }

    @Test
    fun computeFrameSourceRect_supportsHorizontalStripGridAndDownsampledBitmap() {
        val stripClip = AnimalSpriteClipSpec(
            state = "hop",
            sheet = "white_rabbit/hop.webp",
            frameWidth = 256,
            frameHeight = 256,
            frameCount = 6,
        )
        val stripFrame3 = stripClip.computeFrameSourceRect(
            frameIndex = 3,
            sheetWidthPx = 256 * 6,
            sheetHeightPx = 256,
        )
        assertEquals(256 * 3, stripFrame3.x)
        assertEquals(0, stripFrame3.y)
        assertEquals(256, stripFrame3.width)
        assertEquals(256, stripFrame3.height)

        val gridClip = AnimalSpriteClipSpec(
            state = "hop",
            sheet = "/assets/Frog/Jump.png",
            frameWidth = 246,
            frameHeight = 300,
            frameCount = 25,
            columns = 5,
            rows = 5,
        )
        // Full resolution 1230x1500, frame 7 -> row 1, col 2
        val fullRect = gridClip.computeFrameSourceRect(
            frameIndex = 7,
            sheetWidthPx = 1230,
            sheetHeightPx = 1500,
        )
        assertEquals(492, fullRect.x)
        assertEquals(300, fullRect.y)
        assertEquals(246, fullRect.width)
        assertEquals(300, fullRect.height)

        // Downsampled 2x (inSampleSize = 2 -> 615x750)
        val downsampledRect = gridClip.computeFrameSourceRect(
            frameIndex = 7,
            sheetWidthPx = 615,
            sheetHeightPx = 750,
        )
        assertEquals(246, downsampledRect.x)
        assertEquals(150, downsampledRect.y)
        assertEquals(123, downsampledRect.width)
        assertEquals(150, downsampledRect.height)
    }

    @Test
    fun frameIndexAt_handlesLoopOneShotPingPongAndInvalidTimestamps() {
        val loopClip = AnimalSpriteClipSpec(
            state = "walk",
            sheet = "boar/walk.webp",
            frameWidth = 200,
            frameHeight = 200,
            frameCount = 4,
            fps = 4f,
            loop = true,
            pingPong = false,
        )
        assertEquals(0, loopClip.frameIndexAt(0.0f))
        assertEquals(1, loopClip.frameIndexAt(0.26f))
        assertEquals(3, loopClip.frameIndexAt(0.76f))
        assertEquals(0, loopClip.frameIndexAt(1.01f))
        assertEquals(0, loopClip.frameIndexAt(-5f))
        assertEquals(0, loopClip.frameIndexAt(Float.NaN))
        assertEquals(0, loopClip.frameIndexAt(Float.POSITIVE_INFINITY))

        val oneShotClip = loopClip.copy(loop = false)
        assertEquals(0, oneShotClip.frameIndexAt(0.0f))
        assertEquals(3, oneShotClip.frameIndexAt(10.0f))

        val pingPongClip = AnimalSpriteClipSpec(
            state = "fly",
            sheet = "bird/fly.webp",
            frameWidth = 200,
            frameHeight = 200,
            frameCount = 4,
            startFrame = 0,
            endFrame = 3,
            fps = 1f,
            loop = true,
            pingPong = true,
        )
        // Sequence: 0, 1, 2, 3, 2, 1, 0...
        assertEquals(0, pingPongClip.frameIndexAt(0.1f))
        assertEquals(1, pingPongClip.frameIndexAt(1.1f))
        assertEquals(2, pingPongClip.frameIndexAt(2.1f))
        assertEquals(3, pingPongClip.frameIndexAt(3.1f))
        assertEquals(2, pingPongClip.frameIndexAt(4.1f))
        assertEquals(1, pingPongClip.frameIndexAt(5.1f))
        assertEquals(0, pingPongClip.frameIndexAt(6.1f))
    }

    @Test
    fun computePivotAnchoredDstRect_anchorsBottomCenterAndGuardsInvalidCanvas() {
        val clip = AnimalSpriteClipSpec(
            state = "idle",
            sheet = "white_rabbit/idle.webp",
            frameWidth = 200,
            frameHeight = 100,
            frameCount = 1,
            pivot = SpritePivot.BOTTOM_CENTER,
        )

        val dst = clip.computePivotAnchoredDstRect(
            canvasWidthPx = 400f,
            canvasHeightPx = 300f,
            cellWidthPx = 200,
            cellHeightPx = 100,
            fillRatio = 1f,
        )
        assertEquals(400, dst.width)
        assertEquals(200, dst.height)
        assertEquals(0, dst.x)
        assertEquals(100, dst.y)
        assertEquals(300, dst.y + dst.height)

        assertEquals(
            SpriteDstRect(0, 0, 0, 0),
            clip.computePivotAnchoredDstRect(canvasWidthPx = 0f, canvasHeightPx = -10f),
        )
        assertEquals(
            SpriteDstRect(0, 0, 0, 0),
            clip.computePivotAnchoredDstRect(canvasWidthPx = Float.NaN, canvasHeightPx = 100f),
        )
    }

    @Test
    fun backwardCompatibility_returnsNullOrEmptyOnMissingOrMalformedManifest() {
        assertEquals(AnimalSpriteManifest.EMPTY, AnimalSpriteManifestLoader.parseJson(""))
        assertEquals(AnimalSpriteManifest.EMPTY, AnimalSpriteManifestLoader.parseJson("{not valid json"))

        val partialJson = """
            {
              "animals": {
                "broken_animal": {
                  "states": {
                    "idle": { "sheet": "", "frameWidth": -1, "frameHeight": 100, "frameCount": 4 }
                  }
                },
                "kitten": {
                  "states": {
                    "idle": { "sheet": "kitten/idle.webp", "frameWidth": 256, "frameHeight": 256, "frameCount": 4 }
                  }
                }
              }
            }
        """.trimIndent()
        val manifest = AnimalSpriteManifestLoader.parseJson(partialJson)
        assertNull(manifest.animal("broken_animal"))
        assertNotNull(manifest.animal("kitten"))

        // Existing asset -> resolves requested or fallback state
        val resolved = AnimalSpriteManifestLoader.resolveOrFallback(
            manifest = manifest,
            animalId = "kitten",
            state = "hop",
            fallbackState = "idle",
            hasSheetAsset = { path -> path == "animals/kitten/idle.webp" },
        )
        assertNotNull(resolved)
        assertEquals("idle", resolved!!.state)

        // Missing sheet file on disk -> returns null so legacy renderer takes over
        val missingAsset = AnimalSpriteManifestLoader.resolveOrFallback(
            manifest = manifest,
            animalId = "kitten",
            state = "idle",
            hasSheetAsset = { false },
        )
        assertNull(missingAsset)

        // Unknown species -> returns null
        val unknownSpecies = AnimalSpriteManifestLoader.resolveOrFallback(
            manifest = manifest,
            animalId = "unicorn",
            state = "idle",
            hasSheetAsset = { true },
        )
        assertNull(unknownSpecies)
    }

    @Test
    fun ecosystemManifestSpriteResolver_mapsElephantBeaverAndBoarStatesSafely() {
        // Elephant: idle, walk, speed boosts on agitated/fleeing, walk_rear34 when retreating into horizon
        val elephantIdle = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.FOREST_ELEPHANT,
            behavior = CreatureBehaviorState.ROAMING,
            forestExitProgress = 0f,
            animate = false,
            isAgitated = false,
        )
        assertNotNull(elephantIdle)
        assertEquals("elephant", elephantIdle!!.animalId)
        assertEquals(EcosystemManifestSpriteResolver.STATE_IDLE, elephantIdle.state)
        assertEquals(1f, elephantIdle.speedMultiplier, 0.001f)

        val elephantWalk = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.FOREST_ELEPHANT,
            behavior = CreatureBehaviorState.ROAMING,
            forestExitProgress = 0f,
            animate = true,
            isAgitated = false,
        )!!
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK, elephantWalk.state)
        assertEquals(1f, elephantWalk.speedMultiplier, 0.001f)

        val elephantAgitated = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.FOREST_ELEPHANT,
            behavior = CreatureBehaviorState.AGITATED_CHARGE,
            forestExitProgress = 0f,
            animate = true,
            isAgitated = true,
        )!!
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK, elephantAgitated.state)
        assertTrue(elephantAgitated.speedMultiplier > 1.3f)

        val elephantFleeing = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.FOREST_ELEPHANT,
            behavior = CreatureBehaviorState.FLEEING,
            forestExitProgress = 0f,
            animate = true,
            isAgitated = false,
        )!!
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK, elephantFleeing.state)
        assertTrue(elephantFleeing.speedMultiplier > 1.1f)

        val elephantExit = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.FOREST_ELEPHANT,
            behavior = CreatureBehaviorState.FLEEING,
            forestExitProgress = 0.45f,
            animate = true,
            isAgitated = false,
        )!!
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK_REAR34, elephantExit.state)

        val elephantNaN = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.FOREST_ELEPHANT,
            behavior = CreatureBehaviorState.ROAMING,
            forestExitProgress = Float.NaN,
            animate = true,
            isAgitated = false,
        )!!
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK, elephantNaN.state)

        // Beaver: walk/idle via manifest, ATTACKING_TREE returns null to keep gnaw sheet
        val beaverWalk = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.BEAVER,
            behavior = CreatureBehaviorState.APPROACHING_TREE,
            forestExitProgress = 0f,
            animate = true,
        )!!
        assertEquals("beaver", beaverWalk.animalId)
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK, beaverWalk.state)

        val beaverIdle = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.BEAVER,
            behavior = CreatureBehaviorState.ROAMING,
            forestExitProgress = 0f,
            animate = false,
        )!!
        assertEquals(EcosystemManifestSpriteResolver.STATE_IDLE, beaverIdle.state)

        assertNull(
            EcosystemManifestSpriteResolver.resolveRequest(
                kind = EcosystemCreatureKind.BEAVER,
                behavior = CreatureBehaviorState.ATTACKING_TREE,
                forestExitProgress = 0f,
                animate = true,
            ),
        )

        // Wild Boar: only uses walk_rear34 when animated & retreating into forest horizon
        assertNull(
            EcosystemManifestSpriteResolver.resolveRequest(
                kind = EcosystemCreatureKind.WILD_BOAR,
                behavior = CreatureBehaviorState.ROAMING,
                forestExitProgress = 0f,
                animate = true,
            ),
        )
        assertNull(
            EcosystemManifestSpriteResolver.resolveRequest(
                kind = EcosystemCreatureKind.WILD_BOAR,
                behavior = CreatureBehaviorState.ATTACKING_TREE,
                forestExitProgress = 0f,
                animate = true,
            ),
        )
        assertNull(
            EcosystemManifestSpriteResolver.resolveRequest(
                kind = EcosystemCreatureKind.WILD_BOAR,
                behavior = CreatureBehaviorState.FLEEING,
                forestExitProgress = 0.5f,
                animate = false,
            ),
        )
        val boarExit = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.WILD_BOAR,
            behavior = CreatureBehaviorState.FLEEING,
            forestExitProgress = 0.35f,
            animate = true,
        )!!
        assertEquals("wild_boar", boarExit.animalId)
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK_REAR34, boarExit.state)

        // Rhino: idle, walk, speed boost on charge/flee, walk_rear34 when exiting into forest horizon
        val rhinoIdle = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.RHINO,
            behavior = CreatureBehaviorState.ROAMING,
            forestExitProgress = 0f,
            animate = false,
        )!!
        assertEquals("rhino", rhinoIdle.animalId)
        assertEquals(EcosystemManifestSpriteResolver.STATE_IDLE, rhinoIdle.state)

        val rhinoWalk = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.RHINO,
            behavior = CreatureBehaviorState.ROAMING,
            forestExitProgress = 0f,
            animate = true,
        )!!
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK, rhinoWalk.state)
        assertEquals(1f, rhinoWalk.speedMultiplier, 0.001f)

        val rhinoCharge = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.RHINO,
            behavior = CreatureBehaviorState.AGITATED_CHARGE,
            forestExitProgress = 0f,
            animate = true,
        )!!
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK, rhinoCharge.state)
        assertTrue(rhinoCharge.speedMultiplier > 1.3f)

        val rhinoExit = EcosystemManifestSpriteResolver.resolveRequest(
            kind = EcosystemCreatureKind.RHINO,
            behavior = CreatureBehaviorState.FLEEING,
            forestExitProgress = 0.4f,
            animate = true,
        )!!
        assertEquals(EcosystemManifestSpriteResolver.STATE_WALK_REAR34, rhinoExit.state)
        assertTrue(rhinoExit.speedMultiplier > 1.2f)

        // Other species continue using dedicated controllers / fallbacks
        assertNull(
            EcosystemManifestSpriteResolver.resolveRequest(
                kind = EcosystemCreatureKind.FOREST_BEAR,
                behavior = CreatureBehaviorState.ROAMING,
                forestExitProgress = 0.5f,
                animate = true,
            ),
        )
        assertNull(
            EcosystemManifestSpriteResolver.resolveRequest(
                kind = EcosystemCreatureKind.GIRAFFE,
                behavior = CreatureBehaviorState.ROAMING,
                forestExitProgress = 0f,
                animate = true,
            ),
        )
    }
}
