import emberwood.greet
import korlibs.image.color.Colors
import korlibs.korge.Korge
import korlibs.korge.view.text
import korlibs.math.geom.Size

suspend fun main() = Korge(windowSize = Size(1280, 720), backgroundColor = Colors["#10131a"]) {
    text(greet())
}
