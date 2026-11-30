package org.codeforgelabs.pdfworkspace.feature.workspace.reader

import org.codeforgelabs.pdfworkspace.core.pdf.PdfTile
import kotlin.math.ceil
import kotlin.math.floor

data class ReaderTile(val pageIndex: Int, val region: PdfTile)

internal const val TILE_ZOOM = 3f
internal const val MAX_VISIBLE_TILES = 6

/** Selects the intersecting cells by visible area. Bounds are fractions of the fitted page. */
internal fun visibleTiles(
    pageIndex: Int,
    bucketWidth: Float,
    bucketHeight: Float,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
): List<ReaderTile> {
    val visibleLeft = left.coerceIn(0f, 1f)
    val visibleTop = top.coerceIn(0f, 1f)
    val visibleRight = right.coerceIn(0f, 1f)
    val visibleBottom = bottom.coerceIn(0f, 1f)
    if (visibleLeft >= visibleRight || visibleTop >= visibleBottom) return emptyList()
    val columns = ceil(bucketWidth / TILE_SCREEN_EDGE).toInt().coerceIn(1, PdfTile.MAX_GRID_EDGE)
    val rows = ceil(bucketHeight / TILE_SCREEN_EDGE).toInt().coerceIn(1, PdfTile.MAX_GRID_EDGE)
    val firstColumn = floor(visibleLeft * columns).toInt()
    val firstRow = floor(visibleTop * rows).toInt()
    val lastColumn = ceil(visibleRight * columns).toInt() - 1
    val lastRow = ceil(visibleBottom * rows).toInt() - 1

    return buildList {
        for (row in firstRow..lastRow) {
            for (column in firstColumn..lastColumn) add(PdfTile(column, row, columns, rows))
        }
    }.sortedByDescending { tile ->
        (minOf(visibleRight, tile.right) - maxOf(visibleLeft, tile.left)) *
            (minOf(visibleBottom, tile.bottom) - maxOf(visibleTop, tile.top))
    }.take(MAX_VISIBLE_TILES).map { ReaderTile(pageIndex, it) }
}

private const val TILE_SCREEN_EDGE = 512
