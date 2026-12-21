package fr.lunora

enum class Ambience(val greeting:String, val label:String, val accent:Long, val background:Long, val panel:Long) {
    DAWN("Bonjour","Matin",0xffc7d7f6,0xff152038,0xff2a3d5a),
    DAY("Bonjour","Journée",0xffbcd8ff,0xff101f36,0xff293f5d),
    NIGHT("Bonsoir","Soir",0xffb4ccff,0xff0d172c,0xff243b5c);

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
