package pl.radiola.player

import android.app.Application
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.radio.Favorites
import pl.radiola.player.radio.Reception

class RadiolaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Favorites.init(this)
        Reception.init(this)
        PlayerEngine.init(this)
    }
}
