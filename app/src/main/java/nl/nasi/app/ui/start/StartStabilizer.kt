package nl.nasi.app.ui.start

/** Rijen die uit de index komen; die mogen tijdens de eerste scan niet door elkaar springen. */
private val FROM_USER = setOf("Verder kijken", "Volgende aflevering")

/**
 * Zolang de index onvolledig is: wat in beeld staat blijft op zijn plek, nieuwe dingen komen erachter en het
 * grote plaatje verandert niet meer. Is de index af, dan geldt de gewone volgorde.
 */
class StartStabilizer {
    private var last: StartContent? = null

    @Synchronized
    fun apply(next: StartContent, partial: Boolean): StartContent {
        val previous = last
        val result = if (!partial || previous == null) next else merge(previous, next)
        last = result.takeIf { partial }
        return result
    }

    private fun merge(previous: StartContent, next: StartContent): StartContent {
        // Iets om verder te kijken gaat wel voor: dat heeft iemand zelf gedaan.
        val hero = if (next.hero?.progress != null) next.hero else previous.hero ?: next.hero
        val shelves = next.shelves.map { shelf ->
            val before = previous.shelves.firstOrNull { it.title == shelf.title }
            if (before == null || shelf.title in FROM_USER) return@map shelf
            val kept = before.items.map { it.key }.toSet()
            val added = shelf.items.filterNot { it.key in kept }
            shelf.copy(items = (before.items + added).take(maxOf(before.items.size, shelf.items.size)))
        }
        return StartContent(hero, next.quick, shelves)
    }
}
