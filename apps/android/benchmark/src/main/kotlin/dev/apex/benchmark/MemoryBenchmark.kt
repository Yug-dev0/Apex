package dev.apex.benchmark

import android.os.Bundle
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.platform.app.InstrumentationRegistry
import dev.apex.benchmark.common.ApexDevice
import dev.apex.benchmark.common.Journeys.awaitFotos
import dev.apex.benchmark.common.Journeys.dragFastScroller
import dev.apex.benchmark.common.Journeys.flingFotos
import dev.apex.benchmark.common.Journeys.openViewer
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * §13 memory: total PSS of the app process (Kotlin + Python engine) after a Fotos session on the seeded library
 * (fling, fast scroller, viewer). `dumpsys meminfo` after each iteration; median and max are reported as
 * instrumentation status (`apex.pss.*`) and logged under `ApexBenchmark`. Budget ≤ 350 MB (100k library).
 */
@OptIn(ExperimentalMetricApi::class)
@RunWith(Parameterized::class)
class MemoryBenchmark(private val name: String, private val compilation: CompilationMode) {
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
    fun fotosSessionPss() {
        val samples = mutableListOf<Long>()
        rule.measureRepeated(
            packageName = ApexDevice.PACKAGE,
            metrics = listOf(MemoryUsageMetric(MemoryUsageMetric.Mode.Last)),
            compilationMode = compilation,
            iterations = 3,
            startupMode = null,
            setupBlock = {
                killProcess()
                startActivityAndWait()
                awaitFotos()
            }
        ) {
            flingFotos()
            dragFastScroller()
            openViewer(index = 3, swipes = 3)
            device.waitForIdle()
            ApexDevice.totalPssKb()?.let(samples::add)
        }
        check(samples.isNotEmpty()) { "no PSS sample" }
        val sorted = samples.sorted()
        val median = sorted[sorted.size / 2]
        val max = sorted.last()
        android.util.Log.i("ApexBenchmark", "PSS [$name] median ${median / 1024} MB, max ${max / 1024} MB, samples $samples")
        InstrumentationRegistry.getInstrumentation().sendStatus(
            2,
            Bundle().apply {
                putLong("apex.pss.$name.median_kb", median)
                putLong("apex.pss.$name.max_kb", max)
            }
        )
    }
}
