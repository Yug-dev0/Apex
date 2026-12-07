package dev.apex.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import dev.apex.benchmark.common.ApexDevice
import dev.apex.benchmark.common.Journeys
import dev.apex.benchmark.common.Journeys.awaitFotos
import dev.apex.benchmark.common.Journeys.openArchivosTab
import dev.apex.benchmark.common.Journeys.openSearch
import dev.apex.benchmark.common.Journeys.openSeededFolder
import dev.apex.benchmark.common.Journeys.openShareSheet
import dev.apex.benchmark.common.Journeys.saveShare
import dev.apex.benchmark.common.Journeys.typeSearch
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Archivos open folder (`apex.files.open`: tap → first frame listing the folder), Buscar first results
 * (`apex.search.results`: first key → first frame with results) and the §13 share budget (`apex.share.dismiss`:
 * `Guardar en Apex` → sheet paused, ≤ 200 ms). The app emits these slices (core/designsystem `InteractionTrace`).
 */
@OptIn(ExperimentalMetricApi::class)
@RunWith(Parameterized::class)
class FilesSearchShareBenchmarks(@Suppress("unused") private val name: String, private val compilation: CompilationMode) {
    @get:Rule
    val rule = MacrobenchmarkRule()

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun modes() = Compilation.modes()

        @JvmStatic
        @BeforeClass
        fun seed() = Compilation.seed()
    }

    @Test
    fun archivosOpenFolder() = rule.measureRepeated(
        packageName = ApexDevice.PACKAGE,
        metrics = listOf(TraceSectionMetric("apex.files.open", TraceSectionMetric.Mode.First), FrameTimingMetric()),
        compilationMode = compilation,
        iterations = 10,
        startupMode = null,
        setupBlock = {
            killProcess()
            startActivityAndWait()
            awaitFotos()
            openArchivosTab()
        }
    ) {
        openSeededFolder()
    }

    @Test
    fun searchFirstResults() = rule.measureRepeated(
        packageName = ApexDevice.PACKAGE,
        metrics = listOf(TraceSectionMetric("apex.search.results", TraceSectionMetric.Mode.First), FrameTimingMetric()),
        compilationMode = compilation,
        iterations = 10,
        startupMode = null,
        setupBlock = {
            killProcess()
            startActivityAndWait()
            awaitFotos()
            // The engine answers search: measure typing, not the engine's cold start.
            ApexDevice.awaitEndpoint(timeoutMs = 60_000)
            openSearch()
        }
    ) {
        typeSearch()
    }

    @Test
    fun shareSheetDismiss() {
        val image = Journeys.sharedImage()
        rule.measureRepeated(
            packageName = ApexDevice.PACKAGE,
            metrics = listOf(TraceSectionMetric("apex.share.dismiss", TraceSectionMetric.Mode.First)),
            compilationMode = compilation,
            iterations = 10,
            startupMode = null,
            setupBlock = {
                pressHome()
                openShareSheet(image)
            }
        ) {
            saveShare()
        }
    }
}
