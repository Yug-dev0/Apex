package dev.apex.testing

import dev.apex.engine.ApexEngine
import dev.apex.engine.EngineConfig
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope

val testEngineConfig = EngineConfig(
    dataDir = "/data/files/apex",
    noBackupDir = "/data/no_backup",
    cacheDir = "/data/cache",
    environment = "debug",
    storageBackend = "fake",
    telegramApiId = null,
    telegramApiHash = null,
    relayUrl = null,
    siteUrl = null,
    appVersion = "0.0.0-test",
    deviceNameDefault = "Pixel"
)

/** A [ApexEngine] on virtual time with a [FakeEngineRuntime]; everything runs on the test scheduler. */
class TestEngineHarness(scope: TestScope, val runtime: FakeEngineRuntime = FakeEngineRuntime()) {
    val keeper = FakeProcessKeeper()
    val keys = FakeKeyWrapping()
    private val dispatcher = StandardTestDispatcher(scope.testScheduler)
    val engine = ApexEngine(
        runtime = runtime,
        config = { testEngineConfig },
        wrappingKey = keys::deviceWrappingKey,
        processKeeper = keeper,
        scope = scope.backgroundScope,
        engineDispatcher = dispatcher,
        blockingDispatcher = dispatcher,
        clock = { scope.testScheduler.currentTime },
        tokenFactory = { "test-token-0123456789" }
    )
}
