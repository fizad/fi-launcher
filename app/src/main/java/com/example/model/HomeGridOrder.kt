package com.example.model

data class HomeGridSlot(
    val id: String,
    val app: AppEntry?
)

object HomeGridOrder {
    fun arrangeBottomUp(apps: List<AppEntry>, columns: Int): List<HomeGridSlot> {
        if (apps.isEmpty() || columns <= 0) return emptyList()
        val rows = apps.chunked(columns)
        val result = ArrayList<HomeGridSlot>(rows.size * columns)
        for (rowIndex in rows.lastIndex downTo 0) {
            val row = rows[rowIndex]
            for (app in row) {
                result.add(HomeGridSlot(id = app.componentKey, app = app))
            }
            val missing = columns - row.size
            for (col in 0 until missing) {
                result.add(HomeGridSlot(id = "spacer_${rowIndex}_$col", app = null))
            }
        }
        return result
    }
}
