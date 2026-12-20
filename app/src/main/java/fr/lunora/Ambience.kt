package fr.lunora

enum class Ambience(val greeting:String, val label:String, val accent:Long, val background:Long, val panel:Long) {
    DAWN("Bonjour","Matin",0xffffb599,0xff19141d,0xff322431),
    DAY("Bonjour","Journée",0xff86e5c4,0xff0a171c,0xff143032),
    NIGHT("Bonsoir","Soir",0xffa5c5ff,0xff090f21,0xff192543);

    companion object {
        fun at(hour:Int, automatic:Boolean) = when {
            !automatic -> NIGHT
            hour in 6..10 -> DAWN
            hour in 11..17 -> DAY
            else -> NIGHT
        }
    }
}

enum class Appearance(val title:String) {
    AUTO("Auto"), LIGHT("Clair"), DARK("Sombre");
    fun isDark(hour:Int) = this==DARK || (this==AUTO && hour !in 6..17)
}
