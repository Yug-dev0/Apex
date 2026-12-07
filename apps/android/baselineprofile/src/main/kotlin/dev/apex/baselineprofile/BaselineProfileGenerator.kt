package dev.apex.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.apex.benchmark.common.ApexDevice
import dev.apex.benchmark.common.Journeys.awaitFotos
import dev.apex.benchmark.common.Journeys.backToFotos
import dev.apex.benchmark.common.Journeys.closeSearch
import dev.apex.benchmark.common.Journeys.dragFastScroller
import dev.apex.benchmark.common.Journeys.flingFotos
import dev.apex.benchmark.common.Journeys.openArchivosTab
import dev.apex.benchmark.common.Journeys.openSearch
import dev.apex.benchmark.common.Journeys.openSeededFolder
import dev.apex.benchmark.common.Journeys.openViewer
import dev.apex.benchmark.common.Journeys.scrollFotosToTop
import dev.apex.benchmark.common.Journeys.typeSearch
import dev.apex.benchmark.common.LibrarySeeder
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Baseline Profile for the journeys of product/android.md §13 on a seeded library: cold start to Fotos (also the
 * startup profile used for dex layout), Fotos fling and fast scroller, viewer open + swipe, Archivos list + open
 * folder, Buscar typing. Startup is recorded separately so the startup profile holds only the launch path.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    companion object {
        @JvmStatic
        @BeforeClass
        fun seed() {
            ApexDevice.spanish()
            val endpoint = ApexDevice.ready()
            LibrarySeeder.ensureLibrary(endpoint)
            ApexDevice.forceStop()
        }
    }

    @Test
    fun startup() = rule.collect(packageName = ApexDevice.PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        awaitFotos()
    }

    @Test
    fun journeys() = rule.collect(packageName = ApexDevice.PACKAGE, includeInStartupProfile = false) {
        pressHome()
        startActivityAndWait()
        awaitFotos()
        flingFotos()
        dragFastScroller()
        scrollFotosToTop()
        openViewer(index = 3, swipes = 3)
        openArchivosTab()
        openSeededFolder()
        backToFotos()
        openSearch()
        typeSearch()
        closeSearch()
    }
}
