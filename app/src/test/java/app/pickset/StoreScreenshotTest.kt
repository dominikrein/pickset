package app.pickset

import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The same screens as [ScreenshotTest] in a 9:16 phone format, as Google Play requires
 * (the long side may be at most twice the short side). Written to docs/store/screenshots.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h711dp-xxhdpi")
class StoreScreenshotTest : ScreenshotTest() {
    override val outDir = "../docs/store/screenshots"
}
