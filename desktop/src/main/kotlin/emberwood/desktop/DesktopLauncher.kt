package emberwood.desktop

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import emberwood.client.EmberwoodGame

fun main() {
    val config = Lwjgl3ApplicationConfiguration().apply {
        setTitle("Emberwood")
        setWindowedMode(1280, 720)
        useVsync(true)
        setForegroundFPS(60)
        setBackBufferConfig(8, 8, 8, 8, 16, 0, 4)
    }
    Lwjgl3Application(EmberwoodGame(), config)
}
