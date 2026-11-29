package emberwood.client

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.utils.ScreenUtils

class Screenshot(private val path: String?, private val afterSeconds: Float) {
    private var elapsed = 0f
    private var done = false

    fun update(delta: Float) {
        if (path == null || done) return
        elapsed += delta
        if (elapsed < afterSeconds) return
        done = true
        val w = Gdx.graphics.backBufferWidth
        val h = Gdx.graphics.backBufferHeight
        val pixels = ScreenUtils.getFrameBufferPixels(0, 0, w, h, true)
        for (i in 3 until pixels.size step 4) pixels[i] = 255.toByte()
        val pixmap = Pixmap(w, h, Pixmap.Format.RGBA8888)
        pixmap.pixels.put(pixels).flip()
        PixmapIO.writePNG(Gdx.files.absolute(path), pixmap)
        pixmap.dispose()
        Gdx.app.exit()
    }

    companion object {
        fun fromEnvironment() = Screenshot(System.getenv("EMBERWOOD_SCREENSHOT"), System.getenv("EMBERWOOD_SCREENSHOT_AFTER")?.toFloatOrNull() ?: 2f)
    }
}
