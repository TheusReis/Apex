package com.nuvio.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

internal object TvDockIcons {
    private val home = variants(
        "Home",
        body = "M4.5 10.4 Q4.5 9.4 5.2 8.8 L11 3.9 Q12 3.1 13 3.9 L18.8 8.8 Q19.5 9.4 19.5 10.4 " +
            "V18.5 Q19.5 20 18 20 H14.5 V15.5 A2.5 2.5 0 0 0 9.5 15.5 V20 H6 Q4.5 20 4.5 18.5 Z",
    )
    private val library = variants(
        "Library",
        body = "M4.2 6.4 H7.8 V19.7 H4.2 Z M10.5 4.2 H14.1 V19.7 H10.5 Z M16.5 7.5 L19.8 6.6 L22 18.7 L18.7 19.6 Z",
    )
    private val achievements = variants(
        "Achievements",
        body = "M7.4 4.4 H16.6 V10.2 A4.6 4.6 0 0 1 7.4 10.2 Z",
        detail = "M7.4 6.1 H3.7 V7.9 Q3.7 11.2 7.6 11.4 M16.6 6.1 H20.3 V7.9 Q20.3 11.2 16.4 11.4 " +
            "M12 15 V19.7 M8.6 19.7 H15.4",
    )
    private val social = variants(
        "Social",
        body = "M15 8.1 A3 3 0 1 1 9 8.1 A3 3 0 1 1 15 8.1 Z " +
            "M6.9 19 Q6 19 6 18.1 V17.6 Q6 14 10 14 H14 Q18 14 18 17.6 V18.1 Q18 19 17.1 19 Z",
        detail = "M6.4 6.6 A2.3 2.3 0 0 0 6.4 11 M17.6 6.6 A2.3 2.3 0 0 1 17.6 11 " +
            "M2.8 17.5 Q2.8 15 5 14.5 M21.2 17.5 Q21.2 15 19 14.5",
    )
    private val search = outline(
        "Search", "M17.4 10.8 A6.6 6.6 0 1 1 4.2 10.8 A6.6 6.6 0 1 1 17.4 10.8 Z M15.7 15.7 L20.2 20.2",
    ) to outline(
        "SearchActive",
        "M18.3 10.8 A7.5 7.5 0 1 1 3.3 10.8 A7.5 7.5 0 1 1 18.3 10.8 Z " +
            "M15.3 10.8 A4.5 4.5 0 1 0 6.3 10.8 A4.5 4.5 0 1 0 15.3 10.8 Z",
        detail = "M16 16 L20.2 20.2",
        filledRing = true,
    )

    fun forTab(tab: HtpcTab, active: Boolean): ImageVector? {
        val icons = when (tab) {
            HtpcTab.Search -> search
            HtpcTab.Home -> home
            HtpcTab.Library -> library
            HtpcTab.Achievements -> achievements
            HtpcTab.Social -> social
            HtpcTab.Profile -> return null
        }
        return if (active) icons.second else icons.first
    }

    val searchActive get() = search.second

    private fun variants(name: String, body: String, detail: String? = null): Pair<ImageVector, ImageVector> =
        outline(name, body, detail) to outline(name + "Active", body, detail, filledBody = true)

    private fun outline(
        name: String,
        body: String,
        detail: String? = null,
        filledBody: Boolean = false,
        filledRing: Boolean = false,
    ): ImageVector = ImageVector.Builder("Dock$name", 24.dp, 24.dp, 24f, 24f).apply {
        val ink = SolidColor(Color.Black)
        if (filledRing) {
            addPath(addPathNodes(body), pathFillType = PathFillType.EvenOdd, fill = ink)
        } else {
            addPath(addPathNodes(body), fill = ink.takeIf { filledBody }, stroke = ink,
                strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }
        if (detail != null) {
            addPath(addPathNodes(detail), stroke = ink,
                strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }
    }.build()
}
