package su.sv.app.memory

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TODO: LeakCanary does not work with instrumented tests that finish activities.
 * The test runner holds a reference to Activity through Instrumentation.
 *
 * For UI leak tests we need one of:
 * 1. Robolectric (JVM tests with fake Android context)
 * 2. Manual heap dump + MAT Analysis
 * 3. Espresso + LeakCanary on real device (check notification)
 *
 * Тесты помечены @Ignore, чтобы пустые заглушки не отображались как успешные.
 */
@Ignore("LeakCanary не интегрирован с instrumented-тестами")
@RunWith(AndroidJUnit4::class)
class MemoryLeakTest {
    @Test
    fun openAndCloseReader_shouldNotLeak() {
        // TODO: implement when LeakCanary instrumentation integration works
        // This test opens reader, closes it, and verifies no leaks.
        // Requires Robolectric or manual MAT analysis.
    }

    @Test
    fun launchAndCloseActivity_shouldNotLeak() {
        // TODO: implement when LeakCanary instrumentation integration works
    }

    // TODO: add memory leak tests for:
    // - Navigation (Modo stack) on back press
    // - Book reader with bookmark (gotoPosition)
    // - Wiki article with image loading
    // - Book download + cancel + re-download
    // - Theme switch (recreate on MainActivity)
    // - News list with infinite scroll
    // - Bookmark creation + deletion
    // - TTS popup open → close
    // - Selection panel open → close
    // - Fullscreen toggle (enter/exit)
}
