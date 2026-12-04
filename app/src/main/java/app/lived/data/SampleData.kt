package app.lived.data

import java.time.LocalDate

/** First-run content so the app feels alive before the user adds their own. */
object SampleData {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day).toEpochDay()

    fun build(): LivedData {
        val today = LocalDate.now()
        val winter = Notebook("winter", "This winter", 0, Dates.endOfSeason(today).toEpochDay(), 1)
        val summer = Notebook("summer", "Summer ’26", 0, d(2026, 8, 31), 2)
        val places = Notebook("places", "Places I’ve been", 1, null, 3)
        val life = Notebook("life", "Life list", 2, null, 4)

        val tromso = Place("Tromsø", "Norway", 69.6492, 18.9553)
        val oslo = Place("Oslo", "Norway", 59.9139, 10.7522)
        var n = 0L
        fun item(nb: Notebook, title: String, lived: Long? = null, place: Place? = null, scene: Scene? = null, note: String = "", fav: Boolean = false, planned: Long? = null) =
            Item("s${++n}", nb.id, title, lived, planned, place, note, null, scene, fav, n)

        val items = listOf(
            item(winter, "Northern lights in Tromsø", d(2026, 11, 19), tromso, Scene.Aurora, "Drove out past the city glow and waited. Worth every frozen minute.", fav = true),
            item(winter, "Ice skating under the lights", d(2026, 11, 12), oslo, Scene.Skating, "Hot chocolate after, numb toes, zero regrets."),
            item(winter, "Sauna, then a cold plunge", d(2026, 11, 10), Place("Oslo fjord", "Norway", 59.9075, 10.7530), Scene.Sauna),
            item(winter, "A Christmas market at dusk", d(2026, 12, 1), Place("Copenhagen", "Denmark", 55.6761, 12.5683), Scene.Market),
            item(winter, "Swim in the sea in December", d(2026, 12, 2), Place("Algarve", "Portugal", 37.0179, -7.9304), Scene.Sea, "Cold for ten seconds, then perfect. A cove all to ourselves."),
            item(winter, "Bake bread from scratch", d(2026, 11, 22), null, Scene.Kitchen),
            item(winter, "Sledding with the kids", d(2026, 11, 29), null, Scene.Snow),
            item(winter, "Hot springs day trip", d(2026, 11, 5), Place("Reykjavík", "Iceland", 64.1466, -21.9426), Scene.Sauna),
            item(winter, "Learn to make fresh pasta"),
            item(winter, "Watch sunrise from a summit", planned = d(2026, 12, 13)),

            item(summer, "Take a boat around the island", d(2026, 8, 3), Place("Hvar", "Croatia", 43.1729, 16.4411), Scene.Sea),
            item(summer, "Eat a real carbonara", d(2026, 6, 20), Place("Rome", "Italy", 41.9028, 12.4964), Scene.Kitchen),
            item(summer, "Sleep under the stars", d(2026, 7, 14), Place("Sardinia", "Italy", 40.1209, 9.0129), Scene.Aurora),
            item(summer, "Learn to surf"),

            item(places, "Sunset at the lighthouse", d(2025, 4, 25), Place("Sintra coast", "Portugal", 38.7804, -9.4989), Scene.Sunset, "Windy cliffs, gold light and the whole Atlantic in front of us.", fav = true),
            item(places, "Walk the old town at night", d(2025, 4, 23), Place("Lisbon", "Portugal", 38.7139, -9.1394), Scene.Market),

            item(life, "See a whale in the wild"),
        )
        return LivedData(listOf(winter, summer, places, life), items, winter.id)
    }
}
