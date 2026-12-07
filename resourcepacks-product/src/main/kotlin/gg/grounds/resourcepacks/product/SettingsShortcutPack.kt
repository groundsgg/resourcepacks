package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.PackEntry
import gg.grounds.resourcepack.api.PackPath
import gg.grounds.resourcepack.api.VanillaPathClaim
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** Keep the vanilla advancements bridge visually quiet until the Settings dialog is ready. */
internal object SettingsShortcutPack {
    private const val WINDOW = "assets/minecraft/textures/gui/advancements/window.png"

    val vanillaClaims = setOf(VanillaPathClaim(PackPath.of(WINDOW)))

    fun entries(): List<PackEntry> =
        listOf(
            PackEntry.bytes(WINDOW, transparent(256)),
            PackEntry.bytes("assets/grounds/textures/gui/settings_shortcut.png", transparent(16)),
        )

    private fun transparent(size: Int): ByteArray =
        ByteArrayOutputStream().use { output ->
            ImageIO.write(BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB), "png", output)
            output.toByteArray()
        }
}
