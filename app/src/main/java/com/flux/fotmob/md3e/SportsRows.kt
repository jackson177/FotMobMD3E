package com.flux.fotmob.md3e

import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/** Keep dense tables aligned. Never add padding to individual numeric columns. */
internal object SportsRows {
    private const val ROLE = 0x7F7E0071

    fun install(list: ViewGroup, p: FluxPalette) {
        if (list.parent?.javaClass?.name?.contains("ViewPager") == true) return
        val table = list.hostId("frameLayout_table_line")
        val player = list.hostId("lblPlayer")
        val event = list.hostId("layout_container")
        val period = list.hostId("textView_period")
        val matches = list.hostId("textView_matches")
        val league = list.hostId("careerLeagueLine")
        val bars = list.hostId("bars")
        val percentile = list.hostId("percentileBarView")
        val placement = list.hostId("textView_placement")
        val value = list.hostId("textView_statValue")
        val team = list.hostId("textView_team")
        val segments = FluxSegments(list, p, 46)

        fun role(v: View): Int {
            (v.getTag(ROLE) as? Int)?.let { return it }
            fun has(id: Int) = id > 0 && v.findViewById<View>(id) != null
            val type = when {
                v.layoutParams.height == ViewGroup.LayoutParams.MATCH_PARENT -> 0
                v.id > 0 && v.id == table -> 1
                v.id > 0 && v.id == league -> 3
                v.javaClass.name.endsWith("CardView") || v.javaClass.name.contains("RecyclerView") -> 0
                has(event) && has(player) -> 2
                has(period) && has(matches) -> 3
                has(bars) || has(percentile) || (has(placement) && has(value)) -> 4
                else -> 0
            }
            v.setTag(ROLE, type)
            if (type != 0) SportsMotion.press(v)
            return type
        }

        fun bind(v: View, type: Int, first: Boolean, last: Boolean) {
            val favorite = type == 1 && (v.isActivated || v.isSelected ||
                FollowingTeams.contains((v.findViewById<View>(team) as? TextView)?.text))
            val color = when {
                favorite -> p.secondaryContainer
                type == 3 && v.id == league -> p.surfaceContainerLow
                else -> p.surfaceContainer
            }
            segments.bind(v, first, last, color = color)
        }

        list.beforeDrawWhileAttached {
            var prior: View? = null
            var previous = 0
            var first = true
            for (i in 0 until list.childCount) {
                val row = list.getChildAt(i)
                if (row.visibility == View.GONE) continue
                val type = role(row)
                val split = previous != type
                prior?.let { bind(it, previous, first, split) }
                prior = if (type > 0) row else null
                previous = type
                first = split
            }
            prior?.let { bind(it, previous, first, true) }
        }
    }
}
