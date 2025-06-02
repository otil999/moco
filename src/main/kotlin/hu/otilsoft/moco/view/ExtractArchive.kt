package hu.otilsoft.moco.view

import hu.otilsoft.moco.OwnerCenterEventHandler
import hu.otilsoft.moco.createPackageExtractor
import hu.otilsoft.moco.imageView
import javafx.application.Platform
import javafx.concurrent.Task
import javafx.fxml.FXML
import javafx.fxml.FXMLLoader
import javafx.fxml.Initializable
import javafx.scene.Scene
import javafx.scene.control.Label
import javafx.scene.control.ProgressBar
import javafx.stage.Modality
import javafx.stage.Stage
import javafx.stage.StageStyle
import java.io.OutputStream
import java.io.PrintStream
import java.net.URL
import java.nio.BufferOverflowException
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.*
import kotlin.io.path.name

class ExtractArchiveDialog {
    fun showAndWait(owner: Stage, archive: Path, destDir: Path, includes: Set<Path>, packageRoot: Path) {
        val stage = Stage()
        val controller = ExtractArchiveController(stage, archive, destDir, includes, packageRoot)
        val dialogName = "extract_package"
        val fxmlLoader = FXMLLoader(this.javaClass.getResource("/${dialogName}.fxml"), ResourceBundle.getBundle(dialogName))
        fxmlLoader.setController(controller)

        stage.scene = Scene(fxmlLoader.load())
        stage.initOwner(owner)
        stage.initModality(Modality.WINDOW_MODAL)
        stage.initStyle(StageStyle.UTILITY)
        stage.showAndWait()
    }
}

class ExtractArchiveController(
    private val stage: Stage,
    private val archive: Path,
    private val destDir: Path,
    private val includes: Set<Path>,
    private val packageRoot: Path
) : Initializable {
    private val packageExtractor = createPackageExtractor(archive)
    private lateinit var resources: ResourceBundle

    @FXML private lateinit var labelArchive: Label
    @FXML private lateinit var labelFile: Label
    @FXML private lateinit var progressBar: ProgressBar

    override fun initialize(url: URL, resources: ResourceBundle) {
        this.resources = resources

        stage.icons.add(imageView(resources,"WINDOW.ICON").image)
        stage.title = resources.getString("WINDOW.TITLE")
        stage.onShown = OwnerCenterEventHandler()

        labelArchive.text = "${resources.getString("LABEL.ARCHIVE")}: ${archive.name}"

        extractPackage()
    }

    private inner class UnpackTask(
        private val destDir: Path,
        private val includes: Set<Path>,
        private val packageRoot: Path
    ) : Task<Any>() {
        override fun call(): Any {
            var cnt = 0.0
            packageExtractor.extract(destDir, includes, packageRoot) {
                line -> if (packageExtractor.isExtracted(line)) {
                    Platform.runLater {
                        labelFile.text = "${resources.getString("LABEL.ARCHIVE")}: $line"
                        progressBar.progress = cnt++ / includes.size
                    }
                }
            }
            return Any()
        }

        override fun succeeded() {
            Platform.runLater {
                progressBar.progress = 1.0
                stage.close()
            }
        }
    }

    /*
    private inner class ProgressBarOutputStream : PrintStream() {
        private val buffer = ByteArray(1024)
        private var index = 0
        private var cnt = 0.0

        override fun write(b: Int) {
            if (index == buffer.size) {
                throw BufferOverflowException()
            }
            buffer[index++] = b.toByte()
            if (b.toChar() == '\n') {
                val line = String(buffer.take(index - 1).toByteArray()).trim()
                if (packageExtractor.isExtracted(line)) {
                    Platform.runLater {
                        labelFile.text = "${resources.getString("LABEL.ARCHIVE")}: $line"
                        progressBar.progress = cnt++ / includes.size
                    }
                }
                index = 0
            }
        }
    }
     */

    private fun extractPackage() {
        Thread(
            UnpackTask(destDir, includes, packageRoot),
            "UnpackTaskRunnerThread"
        ).start()
    }
}
