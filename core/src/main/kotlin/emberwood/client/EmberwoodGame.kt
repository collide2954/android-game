package emberwood.client

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder

class EmberwoodGame : ApplicationAdapter() {
    private lateinit var camera: PerspectiveCamera
    private lateinit var batch: ModelBatch
    private lateinit var model: Model
    private lateinit var instance: ModelInstance
    private val environment = Environment()
    private val screenshot = Screenshot.fromEnvironment()

    override fun create() {
        camera = PerspectiveCamera(50f, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat()).apply {
            position.set(0f, 6f, 6f)
            lookAt(0f, 0f, 0f)
            near = 0.1f
            far = 100f
            update()
        }
        batch = ModelBatch()
        model = ModelBuilder().createBox(
            2f, 2f, 2f,
            Material(ColorAttribute.createDiffuse(Color.valueOf("FF8A3C"))),
            (VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong(),
        )
        instance = ModelInstance(model)
        environment.set(ColorAttribute(ColorAttribute.AmbientLight, 0.3f, 0.3f, 0.4f, 1f))
        environment.add(DirectionalLight().set(0.9f, 0.85f, 0.8f, -1f, -0.8f, -0.4f))
    }

    override fun render() {
        instance.transform.rotate(0f, 1f, 0f, Gdx.graphics.deltaTime * 40f)
        Gdx.gl.glViewport(0, 0, Gdx.graphics.backBufferWidth, Gdx.graphics.backBufferHeight)
        Gdx.gl.glClearColor(0.04f, 0.03f, 0.08f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        batch.begin(camera)
        batch.render(instance, environment)
        batch.end()
        screenshot.update(Gdx.graphics.deltaTime)
    }

    override fun resize(width: Int, height: Int) {
        camera.viewportWidth = width.toFloat()
        camera.viewportHeight = height.toFloat()
        camera.update()
    }

    override fun dispose() {
        batch.dispose()
        model.dispose()
    }
}
