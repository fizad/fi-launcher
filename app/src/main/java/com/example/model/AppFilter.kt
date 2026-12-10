package com.example.model

object AppFilter {
    fun filterSlots(slots: List<HomeGridSlot>, rawQuery: String): List<HomeGridSlot> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return slots

        val prefixMatches = ArrayList<HomeGridSlot>()
        val substringMatches = ArrayList<HomeGridSlot>()

        for (slot in slots) {
            val app = slot.app ?: continue
            if (app.label.startsWith(query, ignoreCase = true)) {
                prefixMatches.add(slot)
            } else if (app.label.contains(query, ignoreCase = true)) {
                substringMatches.add(slot)
            }
        }
        prefixMatches.addAll(substringMatches)
        return prefixMatches
    }
}
