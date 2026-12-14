package com.example.model.spritesheet

import android.content.Context
import com.example.model.safeCoerceIn
import java.util.concurrent.ConcurrentHashMap

/**
 * Pure-Kotlin loader and validator for `assets/animals/animals_manifest.json`.
 *
 * Designed for 100% backward compatibility with existing hard-coded creature controllers:
 * missing manifests, malformed JSON, unknown animals, or missing sheet binaries never throw
 * and return `EMPTY` / `null` so callers seamlessly fall back to legacy assets.
 */
object AnimalSpriteManifestLoader {
    const val DEFAULT_MANIFEST_DIR = "animals"
    const val DEFAULT_MANIFEST_PATH = "animals/animals_manifest.json"

    private val cachedManifests = ConcurrentHashMap<String, AnimalSpriteManifest>()

    /** Clears in-memory manifest caches (primarily for unit tests). */
    fun clearCache() {
        cachedManifests.clear()
    }

    /**
     * Loads and caches [AnimalSpriteManifest] from Android assets.
     * Returns [AnimalSpriteManifest.EMPTY] when the asset is missing or invalid.
     */
    fun loadFromAssets(
        context: Context,
        assetPath: String = DEFAULT_MANIFEST_PATH,
        forceReload: Boolean = false,
    ): AnimalSpriteManifest {
        if (!forceReload) {
            cachedManifests[assetPath]?.let { return it }
        }
        val raw = runCatching {
            context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull() ?: return AnimalSpriteManifest.EMPTY

        val parsed = parseJson(raw)
        cachedManifests[assetPath] = parsed
        return parsed
    }

    /**
     * Resolves a clip for `(animalId, state)` only if its backing spritesheet asset actually exists
     * according to [hasSheetAsset], returning `null` so callers can fall back to legacy rendering.
     */
    fun resolveOrFallback(
        manifest: AnimalSpriteManifest,
        animalId: String,
        state: String,
        fallbackState: String? = "idle",
        manifestDir: String = DEFAULT_MANIFEST_DIR,
        hasSheetAsset: (resolvedAssetPath: String) -> Boolean,
    ): AnimalSpriteClipSpec? {
        val entry = manifest.animal(animalId) ?: return null
        val requested = entry.clipFor(state, fallbackState = null)
        if (requested != null) {
            val resolvedPath = requested.resolveAndroidAssetPath(manifestDir)
            if (resolvedPath.isNotEmpty() && hasSheetAsset(resolvedPath)) {
                return requested
            }
        }
        val fbState = fallbackState?.trim()?.takeIf { it.isNotEmpty() && !it.equals(state.trim(), ignoreCase = true) }
            ?: return null
        val fallbackClip = entry.clipFor(fbState, fallbackState = null) ?: return null
        val fallbackPath = fallbackClip.resolveAndroidAssetPath(manifestDir)
        return if (fallbackPath.isNotEmpty() && hasSheetAsset(fallbackPath)) fallbackClip else null
    }

    /**
     * Parses raw JSON text into [AnimalSpriteManifest] without Android `org.json` dependencies.
     * Invalid individual clips are skipped rather than discarding valid siblings.
     */
    fun parseJson(rawJson: String): AnimalSpriteManifest {
        if (rawJson.isBlank()) return AnimalSpriteManifest.EMPTY
        val root = runCatching { MiniJsonParser(rawJson).parseValue() as? Map<*, *> }.getOrNull()
            ?: return AnimalSpriteManifest.EMPTY

        val schemaVersion = root["schemaVersion"].asIntOrNull()?.safeCoerceIn(1, Int.MAX_VALUE) ?: 1
        val defaultPivot = parsePivot(root["defaultPivot"], SpritePivot.BOTTOM_CENTER)
        val rawAnimals = root["animals"] as? Map<*, *> ?: return AnimalSpriteManifest(
            schemaVersion = schemaVersion,
            defaultPivot = defaultPivot,
            animals = emptyMap(),
        )

        val parsedAnimals = LinkedHashMap<String, AnimalSpriteEntry>()
        for ((rawId, rawAnimalVal) in rawAnimals) {
            val id = (rawId as? String)?.trim()?.lowercase().orEmpty()
            val animalMap = rawAnimalVal as? Map<*, *> ?: continue
            if (id.isEmpty()) continue

            val displayName = (animalMap["displayName"] as? String)?.trim().orEmpty()
            val entryFacingRight = animalMap["facingRight"].asBooleanOrNull() ?: true
            val entryHeadPitchDownDeg = animalMap["headPitchDownDeg"].asFloatOrNull()
                ?.takeIf { it.isFinite() }
                ?.safeCoerceIn(-45f, 45f) ?: 0f
            val rawStates = animalMap["states"] as? Map<*, *> ?: continue

            val parsedStates = LinkedHashMap<String, AnimalSpriteClipSpec>()
            for ((rawState, rawClipVal) in rawStates) {
                val stateKey = (rawState as? String)?.trim()?.lowercase().orEmpty()
                val clipMap = rawClipVal as? Map<*, *> ?: continue
                if (stateKey.isEmpty()) continue

                val clip = parseClip(
                    stateKey = stateKey,
                    clipMap = clipMap,
                    defaultPivot = defaultPivot,
                    defaultFacingRight = entryFacingRight,
                    defaultHeadPitchDownDeg = entryHeadPitchDownDeg,
                ) ?: continue
                parsedStates[stateKey] = clip
            }

            if (parsedStates.isNotEmpty()) {
                parsedAnimals[id] = AnimalSpriteEntry(
                    id = id,
                    displayName = displayName,
                    facingRight = entryFacingRight,
                    headPitchDownDeg = entryHeadPitchDownDeg,
                    states = parsedStates,
                )
            }
        }

        return AnimalSpriteManifest(
            schemaVersion = schemaVersion,
            defaultPivot = defaultPivot,
            animals = parsedAnimals,
        )
    }

    private fun parseClip(
        stateKey: String,
        clipMap: Map<*, *>,
        defaultPivot: SpritePivot,
        defaultFacingRight: Boolean,
        defaultHeadPitchDownDeg: Float,
    ): AnimalSpriteClipSpec? {
        val sheet = (clipMap["sheet"] as? String)?.trim().orEmpty()
        val frameWidth = clipMap["frameWidth"].asIntOrNull() ?: 0
        val frameHeight = clipMap["frameHeight"].asIntOrNull() ?: 0
        val frameCount = clipMap["frameCount"].asIntOrNull() ?: 0
        if (sheet.isEmpty() || frameWidth <= 0 || frameHeight <= 0 || frameCount <= 0) {
            return null
        }

        val columns = (clipMap["columns"].asIntOrNull() ?: frameCount).safeCoerceIn(1, Int.MAX_VALUE)
        val rows = (clipMap["rows"].asIntOrNull() ?: 1).safeCoerceIn(1, Int.MAX_VALUE)
        val startFrame = (clipMap["startFrame"].asIntOrNull() ?: 0).safeCoerceIn(0, frameCount - 1)
        val endFrame = (clipMap["endFrame"].asIntOrNull() ?: (frameCount - 1)).safeCoerceIn(startFrame, frameCount - 1)
        val fps = clipMap["fps"].asFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: 12f
        val loop = clipMap["loop"].asBooleanOrNull() ?: true
        val pingPong = clipMap["pingPong"].asBooleanOrNull() ?: false
        val pivot = parsePivot(clipMap["pivot"], defaultPivot)
        val facingRight = clipMap["facingRight"].asBooleanOrNull() ?: defaultFacingRight
        val headPitchDownDeg = clipMap["headPitchDownDeg"].asFloatOrNull()
            ?.takeIf { it.isFinite() }
            ?.safeCoerceIn(-45f, 45f) ?: defaultHeadPitchDownDeg

        return AnimalSpriteClipSpec(
            state = stateKey,
            sheet = sheet,
            frameWidth = frameWidth,
            frameHeight = frameHeight,
            frameCount = frameCount,
            columns = columns,
            rows = rows,
            startFrame = startFrame,
            endFrame = endFrame,
            fps = fps,
            loop = loop,
            pingPong = pingPong,
            pivot = pivot,
            facingRight = facingRight,
            headPitchDownDeg = headPitchDownDeg,
        )
    }

    private fun parsePivot(raw: Any?, fallback: SpritePivot): SpritePivot {
        val map = raw as? Map<*, *> ?: return fallback.sanitized()
        val x = map["x"].asFloatOrNull() ?: fallback.x
        val y = map["y"].asFloatOrNull() ?: fallback.y
        return SpritePivot(x = x, y = y).sanitized()
    }

    private fun Any?.asIntOrNull(): Int? = when (this) {
        is Number -> toInt()
        is String -> trim().toIntOrNull()
        else -> null
    }

    private fun Any?.asFloatOrNull(): Float? = when (this) {
        is Number -> toFloat()
        is String -> trim().toFloatOrNull()
        else -> null
    }

    private fun Any?.asBooleanOrNull(): Boolean? = when (this) {
        is Boolean -> this
        is String -> when (trim().lowercase()) {
            "true" -> true
            "false" -> false
            else -> null
        }
        else -> null
    }

    /** Lightweight recursive-descent JSON parser for pure-Kotlin JVM & Android execution. */
    private class MiniJsonParser(private val src: String) {
        private var index = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (index >= src.length) return null
            return when (src[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected char '${src[index]}' at $index")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                index++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    '}' -> {
                        index++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $index")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                index++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    ']' -> {
                        index++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $index")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (index < src.length) {
                val ch = src[index++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (index >= src.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = src[index++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (index + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = src.substring(index, index + 4)
                                sb.append(hex.toInt(16).toChar())
                                index += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = index
            if (src[index] == '-') index++
            while (index < src.length && src[index] in '0'..'9') index++
            var isFloat = false
            if (index < src.length && src[index] == '.') {
                isFloat = true
                index++
                while (index < src.length && src[index] in '0'..'9') index++
            }
            if (index < src.length && (src[index] == 'e' || src[index] == 'E')) {
                isFloat = true
                index++
                if (index < src.length && (src[index] == '+' || src[index] == '-')) index++
                while (index < src.length && src[index] in '0'..'9') index++
            }
            val token = src.substring(start, index)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun parseBoolean(): Boolean = when {
            src.startsWith("true", index) -> {
                index += 4
                true
            }
            src.startsWith("false", index) -> {
                index += 5
                false
            }
            else -> throw IllegalArgumentException("Invalid boolean at $index")
        }

        private fun parseNull(): Any? {
            if (src.startsWith("null", index)) {
                index += 4
                return null
            }
            throw IllegalArgumentException("Invalid null at $index")
        }

        private fun skipWhitespace() {
            while (index < src.length && src[index].isWhitespace()) index++
        }

        private fun peek(): Char? = if (index < src.length) src[index] else null

        private fun expect(expected: Char) {
            if (index >= src.length || src[index] != expected) {
                throw IllegalArgumentException("Expected '$expected' at $index")
            }
            index++
        }
    }
}
