package com.example.model

import kotlin.math.hypot

/**
 * Determines which visual template pipeline [com.example.ui.screens.ColoringScreen] uses:
 * - [VECTOR_FALLBACK]: renders the creature's existing Compose vector illustration desaturated
 *   (`saturation = 0f`) at `alpha = 0.28f` underneath the child's strokes.
 * - [PNG_LINE_ART]: renders the transparent-background black line-art PNG from `assets/coloring/`
 *   as the top overlay above the child's strokes so outlines always remain razor-sharp.
 */
enum class ColoringTemplateMode {
    VECTOR_FALLBACK,
    PNG_LINE_ART,
}

enum class BrushSizeOption(
    val id: String,
    val strokeWidthDp: Float,
) {
    SMALL(id = "small", strokeWidthDp = 10f),
    MEDIUM(id = "medium", strokeWidthDp = 22f),
    LARGE(id = "large", strokeWidthDp = 38f),
}

/**
 * Normalized point (`0f..1f`) inside the drawing paper bounds so toddler strokes stay perfectly
 * aligned across portrait/landscape rotations and different screen aspect ratios.
 */
data class StrokePoint(
    val xNorm: Float,
    val yNorm: Float,
)

/**
 * Immutable finger-drawn crayon or eraser stroke stored for smooth rendering and single-step Undo.
 */
data class StrokePath(
    val points: List<StrokePoint>,
    val colorArgb: Long,
    val strokeWidthDp: Float,
    val isEraser: Boolean = false,
)

data class CrayonColorOption(
    val id: String,
    val nameVi: String,
    val colorArgb: Long,
    val isEraser: Boolean = false,
)

object ColoringCatalog {
    const val PAPER_WHITE_ARGB: Long = 0xFFFFFDF8L
    const val VECTOR_GUIDE_ALPHA: Float = 0.28f
    private const val MIN_POINT_DELTA_NORM: Float = 0.002f

    /**
     * 9 vibrant kid-friendly crayon colors + paper-white Eraser tool.
     */
    val crayonColors: List<CrayonColorOption> = listOf(
        CrayonColorOption(id = "red", nameVi = "Đỏ", colorArgb = 0xFFE53935L),
        CrayonColorOption(id = "orange", nameVi = "Cam", colorArgb = 0xFFFF8A2BL),
        CrayonColorOption(id = "yellow", nameVi = "Vàng nắng", colorArgb = 0xFFFFC933L),
        CrayonColorOption(id = "green", nameVi = "Xanh lá", colorArgb = 0xFF4CAF50L),
        CrayonColorOption(id = "blue", nameVi = "Xanh dương", colorArgb = 0xFF29B6F6L),
        CrayonColorOption(id = "purple", nameVi = "Tím", colorArgb = 0xFF9C6ADEL),
        CrayonColorOption(id = "pink", nameVi = "Hồng", colorArgb = 0xFFFF5C8DL),
        CrayonColorOption(id = "brown", nameVi = "Nâu", colorArgb = 0xFF8D5524L),
        CrayonColorOption(id = "black", nameVi = "Đen", colorArgb = 0xFF23272AL),
    )

    val eraserTool: CrayonColorOption = CrayonColorOption(
        id = "eraser",
        nameVi = "Tẩy",
        colorArgb = PAPER_WHITE_ARGB,
        isEraser = true,
    )

    val allPaletteTools: List<CrayonColorOption> = crayonColors + eraserTool

    /**
     * Resolves whether to load a transparent PNG line-art overlay or fall back to the desaturated
     * Compose vector guide.
     */
    fun resolveTemplateMode(
        coloringAsset: String?,
        assetExists: (String) -> Boolean,
    ): ColoringTemplateMode {
        val resolved = CreatureJournalRepository.resolveColoringAssetPath(coloringAsset)
            ?: return ColoringTemplateMode.VECTOR_FALLBACK
        return if (runCatching { assetExists(resolved) }.getOrDefault(false)) {
            ColoringTemplateMode.PNG_LINE_ART
        } else {
            ColoringTemplateMode.VECTOR_FALLBACK
        }
    }

    fun startStroke(
        strokes: List<StrokePath>,
        startPoint: StrokePoint,
        tool: CrayonColorOption,
        brushSize: BrushSizeOption,
    ): List<StrokePath> {
        val clamped = StrokePoint(
            xNorm = startPoint.xNorm.coerceIn(0f, 1f),
            yNorm = startPoint.yNorm.coerceIn(0f, 1f),
        )
        val next = StrokePath(
            points = listOf(clamped),
            colorArgb = tool.colorArgb,
            strokeWidthDp = brushSize.strokeWidthDp,
            isEraser = tool.isEraser,
        )
        return strokes + next
    }

    fun appendPointToLastStroke(
        strokes: List<StrokePath>,
        nextPoint: StrokePoint,
    ): List<StrokePath> {
        if (strokes.isEmpty()) return strokes
        val last = strokes.last()
        val clamped = StrokePoint(
            xNorm = nextPoint.xNorm.coerceIn(0f, 1f),
            yNorm = nextPoint.yNorm.coerceIn(0f, 1f),
        )
        val prev = last.points.lastOrNull()
        if (prev != null && hypot(clamped.xNorm - prev.xNorm, clamped.yNorm - prev.yNorm) < MIN_POINT_DELTA_NORM) {
            return strokes
        }
        val updated = last.copy(points = last.points + clamped)
        return strokes.dropLast(1) + updated
    }

    fun undoLastStroke(strokes: List<StrokePath>): List<StrokePath> =
        if (strokes.isEmpty()) strokes else strokes.dropLast(1)

    fun clearAllStrokes(): List<StrokePath> = emptyList()
}
