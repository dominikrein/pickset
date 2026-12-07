package app.twinpic

import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The same screens as [ScreenshotTest] in a 9:16 phone format, as Google Play requires
 * (the long side may be at most twice the short side). Written to docs/store/screenshots/<language>.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "de-w400dp-h711dp-xxhdpi")
class StoreScreenshotTest : ScreenshotTest() {
    override val outDir = "../docs/store/screenshots/de"
}

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w400dp-h711dp-xxhdpi")
class StoreScreenshotTestEn : ScreenshotTest() {
    override val outDir = "../docs/store/screenshots/en"
}
