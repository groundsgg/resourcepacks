package gg.grounds.resourcepacks.product

import gg.grounds.gui.pack.toPackContribution
import gg.grounds.resourcepack.api.ByteArrayEntrySource
import gg.grounds.resourcepack.api.PackContribution
import gg.grounds.resourcepack.api.PackDefinition
import gg.grounds.resourcepack.api.PackEntry
import gg.grounds.resourcepack.api.PackEntrySource
import gg.grounds.resourcepack.api.PackPolicy
import gg.grounds.resourcepack.api.VanillaPathPolicy
import gg.grounds.resourcepacks.catalog.GroundsAssetCatalog
import gg.grounds.resourcepacks.catalog.GroundsGuiTheme
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

internal enum class PackRole {
    CONTENT,
    PLATFORM,
}

internal data class PhysicalPack(
    val order: Int,
    val role: PackRole,
    val id: String,
    val uuid: UUID,
    val required: Boolean,
    val definition: PackDefinition,
    val contributions: List<PackContribution>,
)

internal object ProductGraph {
    val packs: List<PhysicalPack>
        get() = secureReleaseInputs().use { it.packs }

    /**
     * Opens every product artwork component before library-gui materialization, pins the exact
     * approved bytes, and keeps those descriptors alive until PackSet commit.
     */
    fun secureReleaseInputs(): SecureSourceInputs = secureReleaseInputs(platformArtDirectory()) {}

    @JvmSynthetic
    internal fun secureReleaseInputs(
        art: Path,
        afterSourcesPinned: () -> Unit,
    ): SecureSourceInputs {
        val held = linkedMapOf<String, HeldSourceFile>()
        try {
            PLATFORM_ARTWORK.forEach { (relative, expected) ->
                val source = HeldSourceFile.capture(art.resolve(relative), expected.size)
                if (
                    source.digests.size != expected.size || source.digests.sha256 != expected.sha256
                ) {
                    source.close()
                    throw java.io.IOException("Product artwork hash mismatch: $relative")
                }
                held[relative] = source
            }
            val packIcon =
                HeldSourceFile.capture(art.resolve(PACK_ICON_SOURCE), PACK_ICON_ARTWORK.size)
            if (
                packIcon.digests.size != PACK_ICON_ARTWORK.size ||
                    packIcon.digests.sha256 != PACK_ICON_ARTWORK.sha256
            ) {
                packIcon.close()
                throw java.io.IOException("Product artwork hash mismatch: $PACK_ICON_SOURCE")
            }
            held[PACK_ICON_SOURCE] = packIcon
            TAB_ARTWORK.forEach { (relative, expected) ->
                val source = HeldSourceFile.capture(art.resolve(relative), MAX_TAB_ARTWORK_BYTES)
                if (
                    source.digests.size != expected.size || source.digests.sha256 != expected.sha256
                ) {
                    source.close()
                    throw java.io.IOException("Product artwork hash mismatch: $relative")
                }
                held[relative] = source
            }
            CHAT_ARTWORK.forEach { (relative, expected) ->
                val source = HeldSourceFile.capture(art.resolve(relative), expected.size)
                if (
                    source.digests.size != expected.size || source.digests.sha256 != expected.sha256
                ) {
                    source.close()
                    throw java.io.IOException("Product artwork hash mismatch: $relative")
                }
                held[relative] = source
            }
            SIDEBAR_ARTWORK.forEach { (relative, expected) ->
                val source = HeldSourceFile.capture(art.resolve(relative), expected.size)
                if (
                    source.digests.size != expected.size || source.digests.sha256 != expected.sha256
                ) {
                    source.close()
                    throw java.io.IOException("Product artwork hash mismatch: $relative")
                }
                held[relative] = source
            }
            MENU_ARTWORK.forEach { (relative, expected) ->
                val source = HeldSourceFile.capture(art.resolve(relative), expected.size)
                if (
                    source.digests.size != expected.size || source.digests.sha256 != expected.sha256
                ) {
                    source.close()
                    throw java.io.IOException("Product artwork hash mismatch: $relative")
                }
                held[relative] = source
            }
            held[PLATFORM_LICENSE_SOURCE] =
                HeldSourceFile.capture(art.resolve("LICENSE"), MAX_LICENSE_BYTES)
            held[CONTENT_LICENSE_SOURCE] =
                HeldSourceFile.capture(
                    contentArtDirectory(art).resolve("LICENSE"),
                    MAX_LICENSE_BYTES,
                )
            ContentContribution.modelSourcePaths.forEach { relative ->
                held[relative] =
                    HeldSourceFile.capture(
                        contentArtDirectory(art).resolve(relative),
                        MAX_CONTENT_MODEL_BYTES,
                    )
            }
            val npc = NpcBundle.capture(npcOutputDirectory(), held)
            afterSourcesPinned()
            val contribution =
                immutableThemeContribution(held.filterKeys { it in PLATFORM_ARTWORK })
                    .withLicense(held.getValue(PLATFORM_LICENSE_SOURCE), PLATFORM_LICENSE_ENTRY)
                    .withTabArtwork(held)
                    .withChatFont(held)
                    .withHud(held)
                    .withSidebarFont(held)
                    .withMenu(held)
                    .withWelcomeFont(held)
                    .withConnectionFont()
                    .withPauseMenu()
                    .withSettingsShortcut()
            val contentContribution =
                ContentContribution.withModels(held)
                    .withLicense(held.getValue(CONTENT_LICENSE_SOURCE), CONTENT_LICENSE_ENTRY)
            val icon =
                ByteArrayEntrySource(
                    held.getValue(PACK_ICON_SOURCE).readBytes(PACK_ICON_ARTWORK.size)
                )
            return SecureSourceInputs.captureWithHeld(
                    createPacks(contribution, contentContribution, npc.contribution, icon),
                    held.values.toList(),
                )
                .also { it.verifyUnchanged() }
        } catch (failure: Throwable) {
            held.values.toList().asReversed().forEach { source ->
                try {
                    source.close()
                } catch (close: Throwable) {
                    failure.addSuppressed(close)
                }
            }
            throw failure
        }
    }

    private fun createPacks(
        platformContribution: PackContribution,
        contentContribution: PackContribution,
        npcContribution: PackContribution,
        packIcon: PackEntrySource,
    ): List<PhysicalPack> =
        listOf(
            PhysicalPack(
                order = 0,
                role = PackRole.CONTENT,
                id = "grounds-content",
                uuid = PackSetConstants.contentUuid,
                required = true,
                definition =
                    PackDefinition(
                        packDescription("Content"),
                        PackSetConstants.packFormat,
                        null,
                        PackPolicy(VanillaPathPolicy.FORBID, PackSetConstants.contentLimits),
                    ),
                contributions = listOf(contentContribution, npcContribution),
            ),
            PhysicalPack(
                order = 1,
                role = PackRole.PLATFORM,
                id = "grounds-platform",
                uuid = PackSetConstants.platformUuid,
                required = true,
                definition =
                    PackDefinition(
                        packDescription("Platform"),
                        PackSetConstants.packFormat,
                        packIcon,
                        PackPolicy(VanillaPathPolicy.ALLOW_CLAIMED, PackSetConstants.platformLimits),
                    ),
                contributions = listOf(platformContribution, DialogueContribution.create()),
            ),
        )

    private fun packDescription(role: String): String =
        "§6Grounds Network\n" + "§fPack » §e$role §7(${GroundsAssetCatalog.catalog.version})"

    /** Materializes library-gui from immutable bytes, never from mutable source paths. */
    private fun immutableThemeContribution(sources: Map<String, HeldSourceFile>): PackContribution {
        val immutableBytes =
            sources.mapValues { (relative, source) ->
                source.readBytes(PLATFORM_ARTWORK.getValue(relative).size)
            }
        return ImmutableSourceFileSystem.open(immutableBytes, MAX_ARTWORK_BYTES).use { fileSystem ->
            GroundsGuiTheme.theme.toPackContribution(fileSystem.root).withImmutableSources()
        }
    }

    private fun PackContribution.withLicense(
        source: HeldSourceFile,
        path: String,
    ): PackContribution =
        PackContribution(
            id,
            supportedFormats,
            entries + PackEntry.bytes(path, source.readBytes(source.digests.size)),
            vanillaClaims,
            provides,
            requires,
        )

    private fun PackContribution.withTabArtwork(
        held: Map<String, HeldSourceFile>
    ): PackContribution {
        val extra =
            TAB_PACK_PATHS.map { (relative, packPath) ->
                PackEntry.bytes(
                    packPath,
                    held.getValue(relative).readBytes(TAB_ARTWORK.getValue(relative).size),
                )
            } +
                listOf(
                    PackEntry.text("assets/grounds/font/tab.json", TabFont.json()),
                    PackEntry.text("assets/grounds/font/tab_labels.json", TabLabelsFont.json()),
                    PackEntry.bytes(
                        "assets/grounds/textures/font/tab_icons.png",
                        TabIcons.texture(),
                    ),
                    PackEntry.bytes(
                        "assets/grounds/textures/font/tab_labels.png",
                        TabLabelsFont.texture(),
                    ),
                )
        return PackContribution(
            id,
            supportedFormats,
            entries + extra,
            vanillaClaims,
            provides,
            requires,
        )
    }

    private fun PackContribution.withSettingsShortcut(): PackContribution =
        PackContribution(
            id,
            supportedFormats,
            entries + SettingsShortcutPack.entries(),
            vanillaClaims + SettingsShortcutPack.vanillaClaims,
            provides,
            requires,
        )

    private fun PackContribution.withPauseMenu(): PackContribution =
        PackContribution(
            id,
            supportedFormats,
            entries + PauseMenuPack.entries(),
            vanillaClaims + PauseMenuPack.vanillaClaims,
            provides,
            requires,
        )

    private fun PackContribution.withMenu(held: Map<String, HeldSourceFile>): PackContribution {
        val sprites =
            MENU_ARTWORK.map { (relative, expected) ->
                PackEntry.bytes(
                    "assets/grounds/textures/font/$relative",
                    held.getValue(relative).readBytes(expected.size),
                )
            }
        val menus = MenuPack.entries() + HubArt.entries(sprites)
        return PackContribution(
            id,
            supportedFormats,
            entries +
                sprites.filterNot { it.path.value.contains("/hub_source_") } +
                menus +
                PopupFonts.entries(menus) +
                CompassOutline.entries() +
                ControlHover.entries(),
            vanillaClaims + MenuPack.vanillaClaims,
            provides,
            requires,
        )
    }

    private fun PackContribution.withWelcomeFont(
        held: Map<String, HeldSourceFile>
    ): PackContribution =
        PackContribution(
            id,
            supportedFormats,
            entries +
                listOf(
                    PackEntry.text("assets/grounds/font/welcome.json", WelcomeFont.json()),
                    PackEntry.bytes(
                        "assets/grounds/textures/font/welcome_logo.png",
                        held
                            .getValue("welcome/logo.png")
                            .readBytes(CHAT_ARTWORK.getValue("welcome/logo.png").size),
                    ),
                    PackEntry.bytes(
                        "assets/grounds/textures/font/welcome_icons.png",
                        WelcomeFont.texture(),
                    ),
                    PackEntry.text(
                        "assets/grounds/licenses/welcome-icons.txt",
                        WelcomeFont.attribution,
                    ),
                ),
            vanillaClaims,
            provides,
            requires,
        )

    private fun PackContribution.withConnectionFont(): PackContribution =
        PackContribution(
            id,
            supportedFormats,
            entries +
                listOf(
                    PackEntry.text("assets/grounds/font/connection.json", ConnectionFont.json()),
                    PackEntry.bytes(
                        "assets/grounds/textures/font/connection_icons.png",
                        ConnectionFont.texture(),
                    ),
                ),
            vanillaClaims,
            provides,
            requires,
        )

    private fun PackContribution.withChatFont(held: Map<String, HeldSourceFile>): PackContribution {
        val logo =
            held.getValue(CHAT_LOGO_SOURCE).readBytes(CHAT_ARTWORK.getValue(CHAT_LOGO_SOURCE).size)
        val entries =
            listOf(
                PackEntry.text("assets/grounds/font/chat.json", ChatFont.json()),
                PackEntry.text("assets/grounds/font/system_badges.json", SystemBadgeFont.json()),
                PackEntry.bytes(
                    "assets/grounds/textures/font/chat/system_badges.png",
                    SystemBadgeFont.texture(),
                ),
                PackEntry.bytes("assets/grounds/textures/font/chat/logo.png", logo),
            ) +
                ChatFont.emojiTextures().map { (name, bytes) ->
                    PackEntry.bytes("assets/grounds/textures/font/chat/$name.png", bytes)
                } +
                ChatFont.signedAliasFonts().map { (path, json) -> PackEntry.text(path, json) }
        return PackContribution(
            id,
            supportedFormats,
            this.entries + entries,
            vanillaClaims,
            provides,
            requires,
        )
    }

    private fun PackContribution.withSidebarFont(
        held: Map<String, HeldSourceFile>
    ): PackContribution {
        val bytes =
            held
                .getValue("sidebar/wordmark-source.png")
                .readBytes(SIDEBAR_ARTWORK.getValue("sidebar/wordmark-source.png").size)
        // Decode every pixel of the original wordmark crop for area filtering. The crop
        // avoids allocating the surrounding transparent 4K canvas in small-heap builds.
        val logo =
            javax.imageio.stream.MemoryCacheImageInputStream(bytes.inputStream()).use { input ->
                val readers = javax.imageio.ImageIO.getImageReaders(input)
                if (!readers.hasNext())
                    throw java.io.IOException("Cannot decode verified original sidebar wordmark")
                val reader = readers.next()
                try {
                    reader.setInput(input, false, true)
                    val params = reader.defaultReadParam
                    params.sourceRegion = java.awt.Rectangle(156, 721, 3555, 702)
                    reader.read(0, params)
                } finally {
                    reader.dispose()
                }
            }
        return PackContribution(
            id,
            supportedFormats,
            entries.map { entry ->
                if (entry.path.value == "assets/minecraft/shaders/core/text.vsh") {
                    val shader =
                        entry.source.openStream().use { it.reader(Charsets.UTF_8).readText() }
                    PackEntry.text(
                        entry.path.value,
                        CompassOutline.extend(SidebarHeadShader.extend(shader)),
                    )
                } else entry
            } +
                PackEntry.text("assets/grounds/font/sidebar.json", SidebarFont.json()) +
                PackEntry.text("assets/grounds/font/game_sidebar.json", GameSidebarFont.json()) +
                GameSidebarFont.textures().map { (file, bytes) ->
                    PackEntry.bytes("assets/grounds/textures/font/$file", bytes)
                } +
                PackEntry.text(
                    "assets/grounds/font/sidebar_footer.json",
                    SidebarFont.footerJson(),
                ) +
                SidebarFont.textures(logo).map { (file, bytes) ->
                    PackEntry.bytes("assets/grounds/textures/font/$file", bytes)
                },
            vanillaClaims,
            provides,
            requires,
        )
    }

    private fun PackContribution.withHud(held: Map<String, HeldSourceFile>): PackContribution =
        PackContribution(
            id,
            supportedFormats,
            entries +
                PackEntry.text("assets/grounds/font/hud.json", HudFont.json()) +
                HudFont.textures().map { (name, bytes) ->
                    PackEntry.bytes("assets/grounds/textures/font/$name", bytes)
                } +
                HiddenBossBar.entries() +
                QueueFont.entries(
                    held
                        .getValue(QueueFont.SOCIAL_ICON)
                        .readBytes(MENU_ARTWORK.getValue(QueueFont.SOCIAL_ICON).size)
                ),
            vanillaClaims + HiddenBossBar.vanillaClaims,
            provides,
            requires,
        )

    private fun PackContribution.withImmutableSources(): PackContribution =
        PackContribution(
            id,
            supportedFormats,
            entries.map { entry -> PackEntry(entry.path, entry.source.immutableBytes()) },
            vanillaClaims,
            provides,
            requires,
        )

    private fun PackEntrySource.immutableBytes(): PackEntrySource =
        ByteArrayEntrySource(
            size().let { size ->
                if (size !in 0..MAX_MATERIALIZED_ARTWORK_BYTES) {
                    throw java.io.IOException("Materialized artwork exceeds its byte limit.")
                }
                val bytes = ByteArray(size.toInt())
                openStream().use { input ->
                    var cursor = 0
                    while (cursor < bytes.size) {
                        val read = input.read(bytes, cursor, bytes.size - cursor)
                        if (read < 0) {
                            throw java.io.IOException("Materialized artwork ended while reading.")
                        }
                        cursor += read
                    }
                    if (input.read() >= 0) {
                        throw java.io.IOException("Materialized artwork grew while reading.")
                    }
                }
                bytes
            }
        )

    private fun platformArtDirectory(): Path =
        generateSequence(Path.of(System.getProperty("user.dir")).toAbsolutePath()) { it.parent }
            .first { Files.isRegularFile(it.resolve("settings.gradle.kts")) }
            .resolve("art/platform")

    private fun contentArtDirectory(platformArt: Path): Path = platformArt.parent.resolve("content")

    private fun npcOutputDirectory(): Path =
        generateSequence(Path.of(System.getProperty("user.dir")).toAbsolutePath()) { it.parent }
            .first { Files.isRegularFile(it.resolve("settings.gradle.kts")) }
            .resolve("build/generated/npc-models")

    private data class ArtworkExpectation(val size: Long, val sha256: String)

    private const val MAX_ARTWORK_BYTES = 4L * 1024
    private const val MAX_TAB_ARTWORK_BYTES = 256L * 1024
    private const val MAX_MATERIALIZED_ARTWORK_BYTES = 1024L * 1024
    private const val MAX_LICENSE_BYTES = 16L * 1024
    private const val MAX_CONTENT_MODEL_BYTES = 16L * 1024
    private const val PACK_ICON_SOURCE = "pack.png"
    private const val CHAT_LOGO_SOURCE = "chat/logo.png"
    private const val CONTENT_LICENSE_ENTRY = "assets/grounds/legal/content.txt"
    private const val PLATFORM_LICENSE_ENTRY = "assets/grounds/legal/platform.txt"
    private const val PLATFORM_LICENSE_SOURCE = "platform-license"
    private const val CONTENT_LICENSE_SOURCE = "content-license"

    private val PACK_ICON_ARTWORK =
        ArtworkExpectation(
            32_575,
            "319a3bacb127ab5047b0373f86dff54934140b97192fb9d5552209be3fea210a",
        )

    private val TAB_ARTWORK =
        linkedMapOf(
            "tab/logo.png" to
                ArtworkExpectation(
                    35_236,
                    "6bbed2d5cceb0c34392d5fca7dbdc7257f989c0fd451e8ef240217de8189a7ae",
                ),
            "tab/badge_left.png" to
                ArtworkExpectation(
                    85,
                    "62d9bea27a1ce0452d1308f26ebdb259f8ebdec036a87db4476fe92c72fcce0d",
                ),
            "tab/badge_middle.png" to
                ArtworkExpectation(
                    81,
                    "7a2c1ae0457ac9ddfd76a4b9b9ae985c1772ffd1afa5f1ba6ed25428c299e6e8",
                ),
            "tab/badge_right.png" to
                ArtworkExpectation(
                    90,
                    "5ce1ffa4f916075b2038951635e8fb700b92df1d0cd4d28abb8123c772754c24",
                ),
        )

    private val TAB_PACK_PATHS =
        linkedMapOf(
            "tab/logo.png" to "assets/grounds/textures/font/tab_logo.png",
            "tab/badge_left.png" to "assets/grounds/textures/font/tab_badge_left.png",
            "tab/badge_middle.png" to "assets/grounds/textures/font/tab_badge_middle.png",
            "tab/badge_right.png" to "assets/grounds/textures/font/tab_badge_right.png",
        )

    private val CHAT_ARTWORK =
        linkedMapOf(
            "welcome/logo.png" to
                ArtworkExpectation(
                    157005,
                    "62df814fd15d788e94eb2ab7f83a9ff27d1de0d19737801a22e5eab2155ffd21",
                ),
            CHAT_LOGO_SOURCE to
                ArtworkExpectation(
                    32_575,
                    "319a3bacb127ab5047b0373f86dff54934140b97192fb9d5552209be3fea210a",
                ),
        )

    /**
     * Dialog-body menu sprites; `menu/x.png` ships as `assets/grounds/textures/font/menu/x.png`.
     */
    private val SIDEBAR_ARTWORK =
        linkedMapOf(
            "sidebar/wordmark-source.png" to
                ArtworkExpectation(
                    3_488_286,
                    "8c355d4adf2295259242b22264f8b47ccb01e14972b5892fa01f31219ca3fafb",
                )
        )

    private val MENU_ARTWORK =
        linkedMapOf(
            "menu/compass_fallback_small.png" to
                ArtworkExpectation(
                    1043,
                    "82fddffb2ca013ad21ba3a0d5a4e439c340e885e3791d543ab724472c97696aa",
                ),
            "menu/compass_fallback_featured.png" to
                ArtworkExpectation(
                    1415,
                    "b32d37548f1030affc9258cd14b3f359e7d304b8a3b26323014f7752b6737a4d",
                ),
            "menu/compass_fallback_wide_left.png" to
                ArtworkExpectation(
                    1278,
                    "2dbacbdbe822d1141b249807975f463224deef11d5e5a35ef0151c9805fde464",
                ),
            "menu/compass_fallback_wide_right.png" to
                ArtworkExpectation(
                    701,
                    "de2337686ab395fe005c07780b12f8bd225975816ded139b3af41c873fa2228d",
                ),
            "menu/compass_fallback_detail_left.png" to
                ArtworkExpectation(
                    1154,
                    "7cc37927300acd5b9280f44f4528df3e17bbc2fbbb5548647c57adffae4180e1",
                ),
            "menu/compass_fallback_detail_right.png" to
                ArtworkExpectation(
                    602,
                    "dfe1e1d5e766b887f58fc0bc801a77a5286cf77051f63bb55e798ffcdd8af66e",
                ),
            "menu/compass_bedwars_small.png" to
                ArtworkExpectation(
                    17980,
                    "e53e336dced2e7d692bd29179b7715f77bdd50f68a315100c82e4330d53a1083",
                ),
            "menu/hub_source_bedwars.png" to
                ArtworkExpectation(
                    73759,
                    "181f50039015cb6aa6f7a9feb182eb15351613286ce9cd3cb5588f26cd7dd5be",
                ),
            "menu/hub_source_city.png" to
                ArtworkExpectation(
                    3609452,
                    "af9461f0cb3755ace9a01196836d2d5a4f01acf6d46feb56af849a8cdb991ad2",
                ),
            "menu/hub_source_duel.png" to
                ArtworkExpectation(
                    141523,
                    "857a1bacf9e4a8f6397689a9a1b28b8ba2cb8532ada9e139b00b6931b83c80f7",
                ),
            "menu/hub_source_getdown.png" to
                ArtworkExpectation(
                    91550,
                    "3070a0ad97da25ec77f64777a6d9dc816c2d66e607fdd0b1184c4ea29d6daa29",
                ),
            "menu/hub_source_survivalgames.png" to
                ArtworkExpectation(
                    95436,
                    "1d7a376618d2d11fbcae6da75d172b763f6251aa02d02b4d350ded7d15eb9dc4",
                ),
            "menu/hub_source_worlds.png" to
                ArtworkExpectation(
                    3013,
                    "6412a12e75d6330d7ab5ba35cc677cf4e5c9e2bb27ee898c5939f601d11905e8",
                ),
            "menu/compass_bedwars_featured.png" to
                ArtworkExpectation(
                    40511,
                    "ea7bd7d9e09cceb2c48501be0e60a88cc327f0a523e1050b87c9b2d0a7fd781d",
                ),
            "menu/compass_bedwars_wide_left.png" to
                ArtworkExpectation(
                    40330,
                    "bf51d5748f65f937376b4a277166e7691fb8126c3799a01868c44b55d9d0405e",
                ),
            "menu/compass_bedwars_wide_right.png" to
                ArtworkExpectation(
                    35587,
                    "0a0c1d130c9aad36f064749cdaacc73fc75024566b26a593a0b32d8aaf466522",
                ),
            "menu/compass_bedwars_detail_left.png" to
                ArtworkExpectation(
                    26051,
                    "945135ae9964d88fc8b2531475cb65be43309db83ee7756c1a462a19d24f256d",
                ),
            "menu/compass_bedwars_detail_right.png" to
                ArtworkExpectation(
                    21860,
                    "75ab5ff147669b7ff9dbd4eab26ee0fdb23b4454140eb619eb05b971538f8369",
                ),
            "menu/compass_duel_small.png" to
                ArtworkExpectation(
                    17307,
                    "532ab4814eac0905bbed8415cd49d5cd35ae8aed40939ba17127e447011a4987",
                ),
            "menu/compass_duel_featured.png" to
                ArtworkExpectation(
                    41057,
                    "e417889e8288bdb5399a805f41c646af66ea552a58dc49de1309a53e8e794640",
                ),
            "menu/compass_duel_wide_left.png" to
                ArtworkExpectation(
                    37623,
                    "08a064997193f27dda1fbb158a111e7b6ab75077b8c0fdacba1ffec2e12332b9",
                ),
            "menu/compass_duel_wide_right.png" to
                ArtworkExpectation(
                    36902,
                    "bf30a05c218e3091822f7bee9e5d06a99758baf87c430a90d6535532b6fa85c6",
                ),
            "menu/compass_duel_detail_left.png" to
                ArtworkExpectation(
                    23487,
                    "5eae5c9e97b0c87298e98bff52916e98e68f08f1ae0d0f83146bc391b8bfda86",
                ),
            "menu/compass_duel_detail_right.png" to
                ArtworkExpectation(
                    22619,
                    "a36745814080df20f268878a944bd9d4b4992b4e0d0e81cc78d37e8629943f27",
                ),
            "menu/compass_getdown_small.png" to
                ArtworkExpectation(
                    18593,
                    "a7b22eec26454737b86aabd45f932b370631a93f20183c52a939c6d4ac83d412",
                ),
            "menu/compass_getdown_featured.png" to
                ArtworkExpectation(
                    42474,
                    "fa88c7bd388778f49af72f7cab5e8f14f290c13d9946649271d9dda4f94d7d93",
                ),
            "menu/compass_getdown_wide_left.png" to
                ArtworkExpectation(
                    40524,
                    "95addeccc962f04b5ec80c58d56e6beae1a482a3fc15f8302f84aacccbe26aab",
                ),
            "menu/compass_getdown_wide_right.png" to
                ArtworkExpectation(
                    37664,
                    "38fc28d38c9fc6dae6fcb614f88d9b4a7f12487b341de882e35a26e24e115e32",
                ),
            "menu/compass_getdown_detail_left.png" to
                ArtworkExpectation(
                    25647,
                    "389f8261518e5d510fd6506b6e0967a95e135892ca5fd14e6fa1ec30373f0d80",
                ),
            "menu/compass_getdown_detail_right.png" to
                ArtworkExpectation(
                    23639,
                    "3fbeb4b54efe2f9900a072117c77009169385c8c8a1cee19a53e1656f75f3bf2",
                ),
            "menu/compass_keystone_small.png" to
                ArtworkExpectation(
                    18337,
                    "971b67d6a2d038effeaeb072ff35c2a74fe7ad128b563982fe3543a44a529e67",
                ),
            "menu/compass_keystone_featured.png" to
                ArtworkExpectation(
                    40851,
                    "58c3537aa2d2ca3d2328ca238275a34c4b84fbc7368ced1c6f6f8da6c84466c8",
                ),
            "menu/compass_keystone_wide_left.png" to
                ArtworkExpectation(
                    38998,
                    "b40c13cb46c7f7d361d0c6e8ea3b42abbe9a21b1ce8181755d55c65e9e7428ad",
                ),
            "menu/compass_keystone_wide_right.png" to
                ArtworkExpectation(
                    38893,
                    "a86cef1355b510221efa0c4f3ec1e0ef4b56eac5279bf1063ba21b8c2f5b5074",
                ),
            "menu/compass_keystone_detail_left.png" to
                ArtworkExpectation(
                    25042,
                    "79679e879df321d403bf038ee6d8ca920ad9ed2331ae0ed5aceec9c088a1d64c",
                ),
            "menu/compass_keystone_detail_right.png" to
                ArtworkExpectation(
                    24614,
                    "b8938ee6a9c6dc597104e80f3c9e3a8f0e98878f2583d9f9614a847acb12f2d8",
                ),
            "menu/compass_survivalgames_small.png" to
                ArtworkExpectation(
                    19632,
                    "7011f96fe63d8e012e2f33f23a07f103b23c6aaecdf7a3e713f1ac9db8d7e092",
                ),
            "menu/compass_survivalgames_featured.png" to
                ArtworkExpectation(
                    44447,
                    "c53889b39b712f64b1195f8fe479007430c4fb07abdf562d0721ff3ee4862b72",
                ),
            "menu/compass_survivalgames_wide_left.png" to
                ArtworkExpectation(
                    43899,
                    "de7cbb70175f9ba974dbf9fd0b03ba7fdfd5d55ec314d8b992e3f19b53590433",
                ),
            "menu/compass_survivalgames_wide_right.png" to
                ArtworkExpectation(
                    42772,
                    "11f6bd1c92a61620f7f3a85125693e0d49bc151189071b6882f89f6b7cd31b68",
                ),
            "menu/compass_survivalgames_detail_left.png" to
                ArtworkExpectation(
                    25005,
                    "20f727b79674be7f4c7f4febbb1b01b762902deef81a22afcccb2caf706836c7",
                ),
            "menu/compass_survivalgames_detail_right.png" to
                ArtworkExpectation(
                    25259,
                    "7eb0ac4411389cd93d314e4d033b4c3782571e9e21fb2e0336824d2d373b58cb",
                ),
            "menu/compass_battlegrounds_small.png" to
                ArtworkExpectation(
                    20489,
                    "208689b6c9971e72decb0d896aafef335b258e93850b500c5502a5203d4b0670",
                ),
            "menu/compass_battlegrounds_featured.png" to
                ArtworkExpectation(
                    45737,
                    "21af1a02d1bfd2ca6a472cbf4f3dba06180fe1c6a376ea0da8ec2b6bc47c8db5",
                ),
            "menu/compass_battlegrounds_wide_left.png" to
                ArtworkExpectation(
                    46010,
                    "c067077db1c0a54bb657ac6c27fbb2e5aac8e4b365128ee799fc8e75409f19dd",
                ),
            "menu/compass_battlegrounds_wide_right.png" to
                ArtworkExpectation(
                    45499,
                    "fb87d78b831210f11b2b9a9fe6dabc3135e3b0b3f7d3165e3b9d3021aa531946",
                ),
            "menu/compass_battlegrounds_detail_left.png" to
                ArtworkExpectation(
                    28741,
                    "3fd2c5f3dfa19a3c5acf428babda2609586d22145e986aaab7582a0ca2840b55",
                ),
            "menu/compass_battlegrounds_detail_right.png" to
                ArtworkExpectation(
                    28136,
                    "d3d2e3f2497e19bc03ad9492e1151c07955740e7931375d715c8966f3fdad192",
                ),
            "menu/compass_badge_0.png" to
                ArtworkExpectation(
                    130,
                    "369163d2b39917b48ef0127de3e0dcb61273189b4081cccdbe8c8114661970f0",
                ),
            "menu/compass_badge_1.png" to
                ArtworkExpectation(
                    131,
                    "c8bbab613122b7b2cd6e7a6de44f36860efbc4c3afd5b3d27c188bbdcd2a99e3",
                ),
            "menu/compass_goal_183.png" to
                ArtworkExpectation(
                    120,
                    "c2e27e1ea8002b5161606f2810cf7deeb9bda5171c480c3e52237fab7f864ed7",
                ),
            "menu/compass_goal_186.png" to
                ArtworkExpectation(
                    122,
                    "198ab4d2fa494214b70f37cea0273f4a1af59a384d0bb3d7d3eda99a95cbc071",
                ),
            "menu/compass_kit_0.png" to
                ArtworkExpectation(
                    7036,
                    "c2b13c2fd8d8971552e2f77bed326af436b216aa29f66b595a96914997e8fb68",
                ),
            "menu/compass_kit_1.png" to
                ArtworkExpectation(
                    6858,
                    "b99970a054965ae366e4e1677d60d4acafb67fab268ea229e2c5d557da50f83d",
                ),
            "menu/compass_kit_2.png" to
                ArtworkExpectation(
                    5799,
                    "1dd0a19deef88c4d0607e423a21f78cadccbc0aae3dc5da38d02f37f897ef629",
                ),
            "menu/compass_kit_3.png" to
                ArtworkExpectation(
                    5938,
                    "755ee4b926cb5b63bbbd997ca19a5bac2e1902d01c1ba2c6d36d29c4717bdbeb",
                ),
            "menu/compass_kit_4.png" to
                ArtworkExpectation(
                    7038,
                    "22cacb7f0424a5dd9379dc961ad7a0831bb4b02c4e501495bafd193249c6ef10",
                ),
            "menu/compass_kit_5.png" to
                ArtworkExpectation(
                    6147,
                    "f13ea965693a3422629da0216f510cbc7aca489f1683afb8b2280ff1a78d3fdf",
                ),
            "menu/compass_kit_6.png" to
                ArtworkExpectation(
                    5938,
                    "7642ccaf104d4630dc8ec8e191b27cd87ddd6909bb6a6c7acc666dffa010865b",
                ),
            "menu/compass_kit_7.png" to
                ArtworkExpectation(
                    6259,
                    "2dfdc8caef5a6326ff4112efdb5b0ab774800a575e60fae627bf771df6f91cfd",
                ),
            "menu/compass_kit_8.png" to
                ArtworkExpectation(
                    5888,
                    "bd1bd8408784ae043a49ee32a9e5b1befbd6d8654937da530d5c72db3076cad5",
                ),
            "menu/compass_kit_long.png" to
                ArtworkExpectation(
                    9732,
                    "f3f8c04fd297fd60fcd687655124e1b6863fef8bbaa3e8cf600a4c4eab08ee61",
                ),
            "menu/compass_choice_duel_0.png" to
                ArtworkExpectation(
                    7518,
                    "9ca71b779e31616b65dfba84d284a3a5317ea411c6bdc676d94ef1e1c17f6d33",
                ),
            "menu/compass_choice_duel_1.png" to
                ArtworkExpectation(
                    9895,
                    "6c3f04d2c18a3a3ea98664a5d342d4bb045525cfb3c329ab7416443799f699c9",
                ),
            "menu/compass_choice_bedwars_0.png" to
                ArtworkExpectation(
                    9202,
                    "0a6136c1de32f0163ecbce18e9a72c7bd3c9b7b5cc8d57eb0ab7cbc4bced7c42",
                ),
            "menu/compass_choice_bedwars_1.png" to
                ArtworkExpectation(
                    10047,
                    "94760857794a15b0376de1c19e226b9c9f4f5909e3d311c1923ab78518c341dd",
                ),
            "menu/compass_choice_getdown_0.png" to
                ArtworkExpectation(
                    8906,
                    "41d930b925ab7d255daaa9285bda3421d81bc1af94372f01236864d9d44119dc",
                ),
            "menu/compass_choice_getdown_1.png" to
                ArtworkExpectation(
                    10697,
                    "7fee2702d5d296b1a76b88ebb35ab49cb9f201969c7eb4da917146950dbf2dca",
                ),
            "menu/compass_choice_keystone_0.png" to
                ArtworkExpectation(
                    8422,
                    "779d0e8635a1d063299c436dd8a052140415f32c021bbb23554e5fb7a3f82d2f",
                ),
            "menu/compass_choice_keystone_1.png" to
                ArtworkExpectation(
                    10440,
                    "37606d0e476d159c845ed20b4b91acfa0ca2c3f0d4fbfac60376f856eb68ae7a",
                ),
            "menu/compass_choice_survivalgames_0.png" to
                ArtworkExpectation(
                    9834,
                    "9ba341ebac5cda0017af2e1eaa2fcfa13a2955a73ec6461d9f23bb4991073436",
                ),
            "menu/compass_choice_survivalgames_1.png" to
                ArtworkExpectation(
                    11835,
                    "1beb6b28c9f666343e117bca34ea88635139e4a8b5ab669a55cebdf2efdf8ac4",
                ),
            "menu/compass_fill.png" to
                ArtworkExpectation(
                    102,
                    "d5e98156479f6557e2cb4f21f7f3784220cbb8c5d1c9177dedb376938ac8a1b1",
                ),
            "menu/v4_material_mode_check_dark.png" to
                ArtworkExpectation(
                    106,
                    "972600e357939cc1f01bfb1667579cc995c163bae11493843c7bf94217507887",
                ),
            "menu/v4_material_mode_wide_automatic.png" to
                ArtworkExpectation(
                    2620,
                    "8213dde2402d752cf8cb2c5aa65f12be57adae8e1e2f3d19e87c0aea10f1681f",
                ),
            "menu/v4_material_mode_wide_manual.png" to
                ArtworkExpectation(
                    2626,
                    "7eba15ca5d7ef2f8952a160833d7d9afb7c417b3ebab7144192692167b5adfa2",
                ),
            "menu/v4_material_popup_selected_gold.png" to
                ArtworkExpectation(
                    2268,
                    "57d365ca6df293afb6678d7240afe783418edd22904a51705681ab3d2fac604e",
                ),
            "menu/v4_current_icon_alerts.png" to
                ArtworkExpectation(
                    264,
                    "a9c80df81deffcd909f5278f7826d3f66f3a33c8488a4646d75edbe72306f1a6",
                ),
            "menu/v4_current_icon_auto_requeue.png" to
                ArtworkExpectation(
                    885,
                    "444fd6c1ac53d148f73b0bc59d4eb94b31026cce000f5d82be26846aac4c0208",
                ),
            "menu/v4_current_icon_chat.png" to
                ArtworkExpectation(
                    779,
                    "ef444903d7f4363b0cd948d22a326d2e321221ef6891bb75881c0b18ce495c38",
                ),
            "menu/v4_current_icon_chat_filter.png" to
                ArtworkExpectation(
                    250,
                    "0958a904153138d4008a1dfcea26ef00a0156ece8347924d4a204118b6319a66",
                ),
            "menu/v4_current_icon_friend_alerts.png" to
                ArtworkExpectation(
                    1019,
                    "87d798aa88d54e77a61689fd7e706193547116f254124300489447bee8c9d024",
                ),
            "menu/v4_current_icon_friend_requests.png" to
                ArtworkExpectation(
                    1014,
                    "d188ff8be0bbe23fd76469b6ada4fe674a2b7afff3603625cce0cce37c211494",
                ),
            "menu/v4_current_icon_gameplay.png" to
                ArtworkExpectation(
                    251,
                    "7161cb7442c5b552151e24a3d416554576f998ed59f453dd11c08a21b751b761",
                ),
            "menu/v4_current_icon_general.png" to
                ArtworkExpectation(
                    948,
                    "f08067d32ed27cf03c8cbab3ae37e3dccdbb2e1b4bc01e499db4966248bd9073",
                ),
            "menu/v4_current_icon_global_chat.png" to
                ArtworkExpectation(
                    916,
                    "5065db35bd317cdf6b472264cd14c7f9d8183fa070f55ffc8fd4db4dec925b65",
                ),
            "menu/v4_current_icon_language.png" to
                ArtworkExpectation(
                    1156,
                    "cf77e108191ac44b87d4aa84248642e8fe6e9adb051ae489e0ea4f8694fd42d0",
                ),
            "menu/v4_current_icon_match_sound.png" to
                ArtworkExpectation(
                    953,
                    "3adfe33446d91df1c48754cda4338c5eb7b0667e9f73a0c37a92ab531015f6aa",
                ),
            "menu/v4_current_icon_mention_sound.png" to
                ArtworkExpectation(
                    610,
                    "04fdad404875de4e992032da2cde10006d6f2d9c64704985a10468efe283ac76",
                ),
            "menu/v4_current_icon_particles.png" to
                ArtworkExpectation(
                    256,
                    "a3e6695a52ac7bf94c4e4bda91e3a8d9a6bee552f32c2a6f6326a9d9d2467a50",
                ),
            "menu/v4_current_icon_party_invites.png" to
                ArtworkExpectation(
                    1018,
                    "d8905e605b42cb4aebccc056fff159a0c1a0b61b82c4a593ffef76155eced203",
                ),
            "menu/v4_current_icon_party_voice.png" to
                ArtworkExpectation(
                    781,
                    "c6046c317071d3b5f5953b3b77f13d8e6388c6bc5a3b2ca813dcdf1fddd56af7",
                ),
            "menu/v4_current_icon_private_messages.png" to
                ArtworkExpectation(
                    974,
                    "ed18e5709ac734d038dfb8a16bcaeb306924eabf3f7ecb040d67b1d786e08800",
                ),
            "menu/v4_current_icon_region.png" to
                ArtworkExpectation(
                    262,
                    "08377a75166c15f74953f18f2e75e6c19b11658e85ba811f23b6486d8d0a856b",
                ),
            "menu/v4_current_icon_region_preference.png" to
                ArtworkExpectation(
                    262,
                    "08377a75166c15f74953f18f2e75e6c19b11658e85ba811f23b6486d8d0a856b",
                ),
            "menu/v4_current_icon_sidebar.png" to
                ArtworkExpectation(
                    1013,
                    "84f8a06b2b8f3d2351c5588a1c88017bade80095da80ead1594748d7eb1984df",
                ),
            "menu/v4_current_icon_social.png" to
                ArtworkExpectation(
                    1030,
                    "16a140f57d81c85da5343bd9d44d379c38a23d9f888eb74079d154f09edfda0b",
                ),
            "menu/v4_current_icon_voice.png" to
                ArtworkExpectation(
                    833,
                    "7ea1f4cdf6da5164b34590636df536b5b0a842525fa44eb100a751311b04084b",
                ),
            "menu/v4_current_icon_voice_hints.png" to
                ArtworkExpectation(
                    801,
                    "ad13db6b1e53312851f657c27f0f6a2d8cfea33230e5e0aaf07cd9e028f79fff",
                ),
            "menu/v4_current_nav_alerts.png" to
                ArtworkExpectation(
                    250,
                    "3b19f2d5c5d2f29b6bc656939a235183880f7222af9ec97bbd85e9a54c003dc5",
                ),
            "menu/v4_current_nav_chat.png" to
                ArtworkExpectation(
                    660,
                    "212221ba07a03e03189fa7cfb04c7f2e2bae57f4004504491ea83adce3319b15",
                ),
            "menu/v4_current_nav_gameplay.png" to
                ArtworkExpectation(
                    239,
                    "bb29921d587b034aa60cc490c357dd2dd441ed34ef9fad3e00f4f35c5193eb31",
                ),
            "menu/v4_current_nav_general.png" to
                ArtworkExpectation(
                    797,
                    "d6e2abf04a4583d2f989d7950aa915126ae6f91a2c6ac49092cdb4569bd7d440",
                ),
            "menu/v4_current_nav_region.png" to
                ArtworkExpectation(
                    240,
                    "45c1444c5cf8c3500703dc4a67bd369e03e9fedf4c3423ea2ca7b1a11f25284a",
                ),
            "menu/v4_current_nav_social.png" to
                ArtworkExpectation(
                    846,
                    "676f475ae63684100e20e307e34b5f0f1499c5387edaa85a58b612179e7a11f1",
                ),
            "menu/v4_current_popup_language.png" to
                ArtworkExpectation(
                    676,
                    "6b3efc49804deeb279b9ad2ac9a60054d22167786b7d5f99b8ca91265fea1fee",
                ),
            "menu/v4_material_tab_square28.png" to
                ArtworkExpectation(
                    574,
                    "344d1e9ea70a6eb3b00ae343293e864c673c417a0d0d119c321a06b0cb8010e6",
                ),
            "menu/v4_material_tab_square28_selected.png" to
                ArtworkExpectation(
                    605,
                    "bac5256cdfc659c6da3f9295149e4a0a402e4ce3d0b979b8854bf53b988831f5",
                ),
            "menu/v4_navigation28_icon_alerts.png" to
                ArtworkExpectation(
                    250,
                    "3b19f2d5c5d2f29b6bc656939a235183880f7222af9ec97bbd85e9a54c003dc5",
                ),
            "menu/v4_navigation28_icon_chat.png" to
                ArtworkExpectation(
                    172,
                    "21535c9aac9524b1b8dfbc831b0d49de60808f209a86340c7e7b9304a70294e2",
                ),
            "menu/v4_navigation28_icon_gameplay.png" to
                ArtworkExpectation(
                    239,
                    "bb29921d587b034aa60cc490c357dd2dd441ed34ef9fad3e00f4f35c5193eb31",
                ),
            "menu/v4_navigation28_icon_general.png" to
                ArtworkExpectation(
                    247,
                    "e9f76fb99296fad9b108eff1d2c07c7323807817f07aec7dbe888621d58ecd54",
                ),
            "menu/v4_navigation28_icon_region.png" to
                ArtworkExpectation(
                    240,
                    "45c1444c5cf8c3500703dc4a67bd369e03e9fedf4c3423ea2ca7b1a11f25284a",
                ),
            "menu/v4_navigation28_icon_social.png" to
                ArtworkExpectation(
                    525,
                    "27fde077bbeb1b5e88bbc233a680f10a000552761cd6c63ddf91e56cfb1a394b",
                ),
            "menu/v4_popup_surface.png" to
                ArtworkExpectation(
                    1095,
                    "f97f817eed659a416bb02a59dba4decffc5fe8408713271e101c407c9b024881",
                ),
            "menu/v4_region_map_backdrop.png" to
                ArtworkExpectation(
                    110,
                    "d957cdaa0d7978d31a18bd4d371438434c0b8237b5f2b4d3f23ce14023426bd9",
                ),
            "menu/v4_region_map_backdrop_edge.png" to
                ArtworkExpectation(
                    77,
                    "6126a0956c91ecdde6529943adab1158d9709a22d6def04b6993e61204de8377",
                ),
            "menu/arrow_left.png" to
                ArtworkExpectation(
                    128,
                    "197849612738a0ce2f9e96f665ac22c0a757b22678f359f948d7f9e53c068a97",
                ),
            "menu/arrow_right.png" to
                ArtworkExpectation(
                    131,
                    "e89e9396dbd5d40192dd9e385f3d30f7357cb9932d829ec53ae84ae332389415",
                ),
            "menu/card_af.png" to
                ArtworkExpectation(
                    243,
                    "7ca0969dfe73de4fe80aa7f3d59bd86566ec0f330eb51568adc2d2df0ccf831f",
                ),
            "menu/card_as.png" to
                ArtworkExpectation(
                    337,
                    "0d52a979191e3224955cafb33cc26122922d239b0fd0f2ccca14ddfa030241b9",
                ),
            "menu/card_eu.png" to
                ArtworkExpectation(
                    357,
                    "ec8e5842ca124705b37fd3058554b7a6a36d4c94247df988e8734b36c80016b2",
                ),
            "menu/card_na.png" to
                ArtworkExpectation(
                    302,
                    "5dd184f865e9c70d6bd0ea62219c40a29e1420408e6d8e989f7bdaed79dcd458",
                ),
            "menu/card_oc.png" to
                ArtworkExpectation(
                    298,
                    "850978003e42e0566872dbf6ef2f7c0999b9950c18c15a23f40eb03f3f2b6b54",
                ),
            "menu/card_sa.png" to
                ArtworkExpectation(
                    213,
                    "bc793640443b0ec55f4ab1f765e832c44119cd6035204e4c0998d0c9a4e37446",
                ),
            "menu/divider.png" to
                ArtworkExpectation(
                    94,
                    "45cb340e1b031ede8d295e4f2ce4015ef7094ac28b7ef694d36d03c244cf8876",
                ),
            "menu/hit_1.png" to
                ArtworkExpectation(
                    73,
                    "d5be3a3ebb8695ea5be637929f38f875fd07926d5b79006fa6bd9884e60c8e56",
                ),
            "menu/hit_128.png" to
                ArtworkExpectation(
                    106,
                    "1f6753c42d4032a5ddc4cbd00eabad4227eba82f25515505877dab0658591030",
                ),
            "menu/hit_16.png" to
                ArtworkExpectation(
                    82,
                    "88f145d2abf6b9397999173941f154e6b8e07df121ff0d27ef227c181a2153e9",
                ),
            "menu/hit_2.png" to
                ArtworkExpectation(
                    75,
                    "469f4de97eb8a644185fa5798cfb77fd67810f5d387c30d62abce9595f6a8333",
                ),
            "menu/hit_256.png" to
                ArtworkExpectation(
                    112,
                    "7b7e1383c5df8190b6207869dea266983ba783681ec98c82ae9263e990acb45c",
                ),
            "menu/hit_32.png" to
                ArtworkExpectation(
                    87,
                    "1955ee969239908c59c5a2d94bb882b67d31fae7f19fd1620ae3e804cbb49e62",
                ),
            "menu/hit_4.png" to
                ArtworkExpectation(
                    75,
                    "4c46856d212d19c456a007df3c5a7ff8d96c7de720ed924f33cec805db6c35bf",
                ),
            "menu/hit_64.png" to
                ArtworkExpectation(
                    100,
                    "1d68d2246495c5d023d77627960f2bf1778bc6365c089aff93cf38b8526d7b5d",
                ),
            "menu/hit_8.png" to
                ArtworkExpectation(
                    79,
                    "99d24af41f65a9b552ec106494c39d8252442eb556c7f5bbf538f7c57db9378e",
                ),
            "menu/icon_globe.png" to
                ArtworkExpectation(
                    205,
                    "b7cd1a03f046ffba54f00909c71534c533516aa9fb465babba69dc6aa89fbabd",
                ),
            "menu/icon_hand.png" to
                ArtworkExpectation(
                    111,
                    "6c62fd61bffd86905c3495904c37241b98bcc0ee36dd77c92ff7627b1e3f39ad",
                ),
            "menu/icon_signal.png" to
                ArtworkExpectation(
                    157,
                    "1eb466558c2cd2b0ee51929abd6160f0ca63f64c6b52ed633af23f0abbcef0db",
                ),
            "menu/map2_af.png" to
                ArtworkExpectation(
                    468,
                    "09ae3b8c03084041f8943c41ccd173e466bde56121291ac521e0c530344da3ef",
                ),
            "menu/map2_as.png" to
                ArtworkExpectation(
                    1_244,
                    "d48aff6683609f93b2145bde2cb2e46773d318575bb0844a8073bcf4917e4376",
                ),
            "menu/map2_as_picked.png" to
                ArtworkExpectation(
                    1_244,
                    "2115b457c9e8e3f41dff55c00b4239a0bc9fd9cb48977940ed2ddfbc9131f5e9",
                ),
            "menu/map2_eu.png" to
                ArtworkExpectation(
                    599,
                    "eceef338db9228c97f82dc0a676038915e5105deae94b8f10df09199ee778d3e",
                ),
            "menu/map2_eu_picked.png" to
                ArtworkExpectation(
                    599,
                    "208c9b87d27a4626d1fa8c5e5d202fb53a1b99feba278a062f9adf5dcb361fc5",
                ),
            "menu/map2_na.png" to
                ArtworkExpectation(
                    1_120,
                    "b197322ee1463745b5b5e55c36c68e35d4e3a0b0ec827da4dec2211d804d91e7",
                ),
            "menu/map2_na_picked.png" to
                ArtworkExpectation(
                    1_120,
                    "3eff6b9f109ee4897c238450349af2b11bc05949db4ddbf7df5ab5839be5b183",
                ),
            "menu/map2_oc.png" to
                ArtworkExpectation(
                    395,
                    "2b706d442983b972d6a9d333611edcd16f8c3574235ffc58236a15530f544d3c",
                ),
            "menu/map2_oc_picked.png" to
                ArtworkExpectation(
                    395,
                    "60e4d1cc774e656c3b9e40aae357f20215d4f66a424ba1682ac1195ab411bc67",
                ),
            "menu/map2_sa.png" to
                ArtworkExpectation(
                    399,
                    "fa11f6c37e22857e78e93773b9b349b73ea7425b569c47300381a7525b6737e2",
                ),
            "menu/map3_af.png" to
                ArtworkExpectation(
                    520,
                    "13f87ebdc4add333df7cbeab960a2626d09494ffb6274a1ab936637aaf00cbcf",
                ),
            "menu/map3_af_picked.png" to
                ArtworkExpectation(
                    685,
                    "3b3a423862206cd080de51d7d16c774530ddcff84ef980e4ef947fd8de316303",
                ),
            "menu/map3_as.png" to
                ArtworkExpectation(
                    1_343,
                    "29f0e45d7e2d8a985fddf04fe599adb14c7a634c8ec48bd6c387e0ff6e6b80f1",
                ),
            "menu/map3_as_picked.png" to
                ArtworkExpectation(
                    1_820,
                    "f927c2e44a1f9276626cbf8a5ce988527956881033a6da0498ad918a9aeb82aa",
                ),
            "menu/map3_eu.png" to
                ArtworkExpectation(
                    651,
                    "84e76f79a43b052e571fc7bb73d481516ab1bc91ccba807483fe1609e97d47c8",
                ),
            "menu/map3_eu_picked.png" to
                ArtworkExpectation(
                    846,
                    "2f87894daf284022d26505a0da7827d1270bc0e870c1cb2b5fbe36cf4a719763",
                ),
            "menu/map3_na.png" to
                ArtworkExpectation(
                    1_220,
                    "b017c1918000e3e92e4de34959634e69f99bc2ff3efdcafddd75e4cd49f31e01",
                ),
            "menu/map3_na_picked.png" to
                ArtworkExpectation(
                    1_627,
                    "95a276de1f225a15bfb976b417a8a5f59a190d8bfa3f6d0c894232d1eebfc155",
                ),
            "menu/map3_oc.png" to
                ArtworkExpectation(
                    429,
                    "630c54660975e1c1c71e9e4974a7017cc5a288eae046fd2921cd44eb64943717",
                ),
            "menu/map3_oc_picked.png" to
                ArtworkExpectation(
                    593,
                    "69862c37ce001e16be508105844eb5d320e051047962d7c313501e7f8b1ae1ac",
                ),
            "menu/map3_sa.png" to
                ArtworkExpectation(
                    437,
                    "7ea0125a44adea449f3ef461ff63a815598cde0522452cf88f58cb27e17fdb5a",
                ),
            "menu/map3_sa_picked.png" to
                ArtworkExpectation(
                    563,
                    "56da1577570d293392f7fa6f46816f0aa77988af436812d61e37f9db3e871115",
                ),
            "menu/map_af.png" to
                ArtworkExpectation(
                    321,
                    "d301eeb129615f9fb6ef3bd1be936cfa5f01a66d539a1cdc5498d41f379cd29a",
                ),
            "menu/map_as.png" to
                ArtworkExpectation(
                    827,
                    "52b8935b10cab896175dc4e9b534410be4e1e593b37db9e100224e7fc79ac18b",
                ),
            "menu/map_as_picked.png" to
                ArtworkExpectation(
                    827,
                    "00ef35622d34c5c8e1c4a283bf9b08466442d1c2ff5cb84a29cc815cc101b650",
                ),
            "menu/map_eu.png" to
                ArtworkExpectation(
                    365,
                    "b156b091199e938a8232364163c3c6c36fcffbbd488c84096c7e4e86ce55a74d",
                ),
            "menu/map_eu_picked.png" to
                ArtworkExpectation(
                    365,
                    "1568a685e3b4a02b628ce36e97bf8dc0cb0f8622b0a35bd92085dad8cb385ccd",
                ),
            "menu/map_na.png" to
                ArtworkExpectation(
                    670,
                    "bf03a0f2418b5b966d262f6897a3f792eef2f6b4d9ff6f42bd5e35ae764baf6b",
                ),
            "menu/map_na_picked.png" to
                ArtworkExpectation(
                    670,
                    "2f81d49dbd2e3dfddac83f618f68feed8860c2fcbfba6d43b5a06936923cf55b",
                ),
            "menu/map_oc.png" to
                ArtworkExpectation(
                    262,
                    "69f44ab1be75c115573a93cc26d44ae649f2d139559e457c183bb6c75030ddeb",
                ),
            "menu/map_oc_picked.png" to
                ArtworkExpectation(
                    262,
                    "05cc8de6a4392d796e58d9f9cf46f740ab521a7dc5b5c6851aba1ba55119faa2",
                ),
            "menu/map_sa.png" to
                ArtworkExpectation(
                    266,
                    "4f3b95637701e453eb2e05b334a00bfd2a1f17a131bdbeb4f5ef7f100307d8c5",
                ),
            "menu/map_sea.png" to
                ArtworkExpectation(
                    348,
                    "38fb275453a1724d315966f2963bb6beefa6e425fd5ab2d44e1d4ea268de0cd5",
                ),
            "menu/map_sea3_l.png" to
                ArtworkExpectation(
                    2_281,
                    "fe233ff66f5f3b0bf42c9019fbbf2a99b909d1d4eee4d347fed082ab79efdb50",
                ),
            "menu/map_sea3_r.png" to
                ArtworkExpectation(
                    2_860,
                    "499a29a22e97059e84f6e0489fabc779f9071e35788b6628e4f5aaebfc2a7845",
                ),
            "menu/map_sea_l.png" to
                ArtworkExpectation(
                    438,
                    "fcb9ffb65e4332d9b688f72389424738f5a95bb398445b7dc9e7fd639d0b6a53",
                ),
            "menu/map_sea_r.png" to
                ArtworkExpectation(
                    441,
                    "f9d3ad43c342e60c0b7496bfbb8ae757a41983fbcaeab1444fb38f8a4393576d",
                ),
            "menu/map_zone.png" to
                ArtworkExpectation(
                    81,
                    "1d2da3bbcfc5868db44a3b8016075fba0158c0b2fc1eb945a27bd3211171ac12",
                ),
            "menu/nav_button.png" to
                ArtworkExpectation(
                    133,
                    "5bac550c855ad2677ae9bac6f24926fa0305ec6170cbfe0852ec43918f777f42",
                ),
            "menu/nav_panel.png" to
                ArtworkExpectation(
                    430,
                    "1a233e1ec812f194a0bbe3d951697a394557d7146d81e75c3cfa60985686ca47",
                ),
            "menu/nav_panel_2.png" to
                ArtworkExpectation(
                    502,
                    "eb6c40c763b40c424fb382a13b88b97d630d77d2188de271f4cae36a212872ab",
                ),
            "menu/nav_panel_3.png" to
                ArtworkExpectation(
                    514,
                    "4981898f5704406e607dc6a0571a282bd9b4db7e17aecd127df94994519bd212",
                ),
            "menu/nav_selected.png" to
                ArtworkExpectation(
                    139,
                    "caa178905b842d568fc0a9b3d38918b3fe7a0ff40d28f9c637b845cc7c002b7d",
                ),
            "menu/selector_clock.png" to
                ArtworkExpectation(
                    289,
                    "bd347663f6e1f123199fa80f1bc513e8698ec9664ef8c3eeead233a340d0c5e8",
                ),
            "menu/selector_globe.png" to
                ArtworkExpectation(
                    288,
                    "266e90b466dd5848c88bf1b649076efdbf7c6311e7f1653af9743252c50bcb70",
                ),
            "menu/selector_seal.png" to
                ArtworkExpectation(
                    215,
                    "81feb1d7139b14ce64d4cb8549b856315814613f89ef16bedc397b4a9a06ee37",
                ),
            "menu/selector_ticket.png" to
                ArtworkExpectation(
                    823,
                    "02c8cf8270a14af83e7470f0541514ca1e75a1f7b4711a82dd73958ace8014df",
                ),
            "menu/selector_ticket_current.png" to
                ArtworkExpectation(
                    821,
                    "92200c2f8fd75205383f62f33ab2c5cc7bc22300c9ffc69848ab78a39dd3ec2b",
                ),
            "menu/selector_ticket_here.png" to
                ArtworkExpectation(
                    859,
                    "1bda3eb02271be9accf73913c2ac5aeb998b33763fb8284284844e77aec623a3",
                ),
            "menu/panel.png" to
                ArtworkExpectation(
                    407,
                    "0cd2c7f7a70a53701b6ce5e75ec6efe8fed7209701a5ffecd0a4363ba9f545db",
                ),
            "menu/pill_1.png" to
                ArtworkExpectation(
                    78,
                    "9e7cf515077d8847d485236cdd76d988625e74da8ddcbba550ecee5fefc56385",
                ),
            "menu/pill_128.png" to
                ArtworkExpectation(
                    122,
                    "b666e26fa1b77e86debda3a01c7c260def8a0e96b883aea64b60e96fa638912c",
                ),
            "menu/pill_16.png" to
                ArtworkExpectation(
                    90,
                    "51c1a79c13d1ce9c1282bf206515042bb3c471b195d8c10889430bca093ce164",
                ),
            "menu/pill_2.png" to
                ArtworkExpectation(
                    82,
                    "769d4f55ecd3d727caa57581648aaba0f388ece3eba7ee80a818e06dda4a8d07",
                ),
            "menu/pill_32.png" to
                ArtworkExpectation(
                    94,
                    "711db4d2b1803ecfc0d7898bf4afdbffb761f6d9fa3cc58d6617ab427862a765",
                ),
            "menu/pill_4.png" to
                ArtworkExpectation(
                    83,
                    "775b2ddb642312a3900cd9fa58a8a80c639006f4b5297e2cc5f141158d0e03a8",
                ),
            "menu/pill_64.png" to
                ArtworkExpectation(
                    113,
                    "2f28036b823590780689ee8e49562ab01f4d2d33691c3d2cc3b8c3bf8a4b494b",
                ),
            "menu/pill_8.png" to
                ArtworkExpectation(
                    87,
                    "1f318131d3147c4b72e32dad477582561a3927c129d8b86d056a60ea79271c97",
                ),
            "menu/pill_l.png" to
                ArtworkExpectation(
                    83,
                    "b225fc1a1c44bf1d2687c7a954fad81a9dd9107aff3c5a6e0851adcc970a1593",
                ),
            "menu/pill_r.png" to
                ArtworkExpectation(
                    83,
                    "2c73d3a21794734158c4ff5bf7d53cf7230102e6de115f044fea3b53295e08d6",
                ),
            "menu/region_panel.png" to
                ArtworkExpectation(
                    588,
                    "8e5825f5b397b92f7eaa1099104158d4b15bef043c32420a550b8a4728011675",
                ),
            "menu/region_panel_l.png" to
                ArtworkExpectation(
                    606,
                    "f5dc182d9d049992c5a87401dac73a4078f8dd3d9f09d6ec4f7349bb24052121",
                ),
            "menu/region_panel_r.png" to
                ArtworkExpectation(
                    608,
                    "2b71987127d825fc8a0fec62ff993a057c2b6ee429a3a9bd9c8fb2fa506b8673",
                ),
            "menu/row.png" to
                ArtworkExpectation(
                    147,
                    "e25804d9002924bd2bd1cdfdbb09993c098cfb769540af4bce5aab1effdabdd9",
                ),
            "menu/row_tall_l.png" to
                ArtworkExpectation(
                    162,
                    "7d779a3459663c93cf93f2af83fcec6eb094dc3e31d10b261e18fbcbcc924bc4",
                ),
            "menu/row_tall_r.png" to
                ArtworkExpectation(
                    165,
                    "8d359d9787a583b1e732a6e5296c264d439eec38f74ad9d037135eec1f102a70",
                ),
            "menu/row_wide_l.png" to
                ArtworkExpectation(
                    138,
                    "bb98a7bbd49a9fbbfba0cef18e13fff08fa61799eb500e460d6f8a8e72ef7c5a",
                ),
            "menu/row_wide_r.png" to
                ArtworkExpectation(
                    141,
                    "78dd9707f4a9a3bcfb7815bdff4bd7484f12dee1ba63e2bd65c6eb6269db123f",
                ),
            "menu/settings_panel.png" to
                ArtworkExpectation(
                    562,
                    "98e0568c2203b21a9e86cda8085b2c3be6767378a369d35b8a60aee1898ba983",
                ),
            "menu/settings_panel_2.png" to
                ArtworkExpectation(
                    640,
                    "a626782a8f6e625d965224505dbe893016609261cab62d7f84c776c381efc126",
                ),
            "menu/tabs_content_3_l.png" to
                ArtworkExpectation(
                    622,
                    "b2c7c94cca510d184ef7488b1411a2e1bff1935e2134c17bfea04ec36ea42f7c",
                ),
            "menu/tabs_content_3_r.png" to
                ArtworkExpectation(
                    624,
                    "9c07bf8537e3a4db84a765aaaee231c9554e1a8218b198e713f6d9611496c897",
                ),
            "menu/tabs_content_panel.png" to
                ArtworkExpectation(
                    562,
                    "98e0568c2203b21a9e86cda8085b2c3be6767378a369d35b8a60aee1898ba983",
                ),
            "menu/toggle_off.png" to
                ArtworkExpectation(
                    126,
                    "ede564a42b07d0670bdc3a29086cce9a436098cb0df39729c4c1163e292f5fab",
                ),
            "menu/toggle_on.png" to
                ArtworkExpectation(
                    129,
                    "00874ff90dd9484221fdf5fc739d50d76a6b7cb8eb075637d3ae644cdea0006c",
                ),
            "menu/v4_aligned_close.png" to
                ArtworkExpectation(
                    159,
                    "d4a26b4644b5961cd7d3bfd260276b46e0612bf5f00136f3454f28906ee83881",
                ),
            "menu/v4_aligned_mode_automatic.png" to
                ArtworkExpectation(
                    193,
                    "7cb1603cda66be62709ed9674895563349ab2b44a50acd63234a842f940b41e4",
                ),
            "menu/v4_aligned_mode_manual.png" to
                ArtworkExpectation(
                    193,
                    "b6ee424745388c3bbff212df4a890b98e49cca7a14f6f141daffa6413bdd2779",
                ),
            "menu/v4_aligned_navigation.png" to
                ArtworkExpectation(
                    99,
                    "392a1f275c0fb81534015a4501daa261dbd6234c109e7e323897e1acd993ee21",
                ),
            "menu/v4_aligned_navigation_edge.png" to
                ArtworkExpectation(
                    75,
                    "2dbb9dede169c734c924888944daa6f3ae5adcca8ded0156ddb65aabb63df16d",
                ),
            "menu/v4_aligned_tab.png" to
                ArtworkExpectation(
                    139,
                    "d8816c71df96303bcc397c83fa22ccc2a214082b51c3d8c57866aa583e4ddcb0",
                ),
            "menu/v4_aligned_tab_selected.png" to
                ArtworkExpectation(
                    141,
                    "9d186c34f099b77a342e7355e886fb7f75f2f5fddc62943e8fd080faf866989f",
                ),
            "menu/v4_card.png" to
                ArtworkExpectation(
                    80,
                    "61120ca7972bbc699bcfc6fd164b59fbf1ce11fdbb72030136b822d515bb9ca0",
                ),
            "menu/v4_card_edge.png" to
                ArtworkExpectation(
                    73,
                    "7b6f2e34f4fbe9a73bfac2a87cc3545cf20a07af1c3f263cc3377d50b69309bc",
                ),
            "menu/v4_card_tall.png" to
                ArtworkExpectation(
                    86,
                    "667dcb5cc6c3fe5f20ff5a0a31a3d2bb7cb08aa782c36d55da6d3574c86dcde2",
                ),
            "menu/v4_card_tall_edge.png" to
                ArtworkExpectation(
                    73,
                    "500712b751e3afe966d7fcdae64dc0e73c472672c2e41b717ce8752ce77b41b6",
                ),
            "menu/v4_close.png" to
                ArtworkExpectation(
                    159,
                    "d4a26b4644b5961cd7d3bfd260276b46e0612bf5f00136f3454f28906ee83881",
                ),
            "menu/v4_compact_card.png" to
                ArtworkExpectation(
                    88,
                    "f0e76ac9bac0481a5645ee2b778d73d2e3702d9ae47a3fac4dcc53482a0b5d31",
                ),
            "menu/v4_compact_card_edge.png" to
                ArtworkExpectation(
                    74,
                    "387b42214b244444c4528015d61ce2c3e046a12b8777811faf0f079791b73a39",
                ),
            "menu/v4_compact_card_long.png" to
                ArtworkExpectation(
                    92,
                    "536358887abd81fa8160fbf995637c225dc5b1b8943eb9f6dce70ca1428f9d6d",
                ),
            "menu/v4_compact_card_long_edge.png" to
                ArtworkExpectation(
                    74,
                    "40e722674961ea83897f8d66a0b6bbf21f3ca90ad7cf7ba173505231c629e14a",
                ),
            "menu/v4_compact_frame_bottom.png" to
                ArtworkExpectation(
                    93,
                    "4c267edabddafdd43dc387fcc2298151cc5312bc481c08c4e1d413a3dadc4203",
                ),
            "menu/v4_compact_frame_fill.png" to
                ArtworkExpectation(
                    88,
                    "f0e76ac9bac0481a5645ee2b778d73d2e3702d9ae47a3fac4dcc53482a0b5d31",
                ),
            "menu/v4_compact_frame_fill_edge.png" to
                ArtworkExpectation(
                    74,
                    "387b42214b244444c4528015d61ce2c3e046a12b8777811faf0f079791b73a39",
                ),
            "menu/v4_compact_frame_left.png" to
                ArtworkExpectation(
                    75,
                    "8be38ce972f6d72196c34584f6b8cac7deb28c39a2b9045ca14c093f92fe3ef2",
                ),
            "menu/v4_compact_frame_right.png" to
                ArtworkExpectation(
                    79,
                    "bbc7af59723d865c7086fdfe6fa8192971c9906ae64cd19bf0a89088855f5ecc",
                ),
            "menu/v4_compact_frame_top.png" to
                ArtworkExpectation(
                    86,
                    "1af701eb1d18f8b98871b6e3eec14a2ceb197de3b83877c0b165aa38694a0b4c",
                ),
            "menu/v4_compact_language.png" to
                ArtworkExpectation(
                    138,
                    "9e55b38bf3f44e11e01a26225a46bd0b26d5c402878591dd77b4d4555c95dc54",
                ),
            "menu/v4_compact_tab.png" to
                ArtworkExpectation(
                    129,
                    "fb7b490ae8f0ed4f408be7e0a8a98188493ceebb7e097f4ac55656e23aa46662",
                ),
            "menu/v4_compact_tab_selected.png" to
                ArtworkExpectation(
                    132,
                    "aa85c7dbc193c5ee094ff754e7a4e1a8af916416759214e31f0b977ca633f725",
                ),
            "menu/v4_concept_card.png" to
                ArtworkExpectation(
                    97,
                    "6de9a580e2a56c5931f9850e5f2ff67f0d9219a911280d61ddcbf9c16b0aaecd",
                ),
            "menu/v4_concept_card_edge.png" to
                ArtworkExpectation(
                    79,
                    "f0e2adeee32154c93253d1ac7247e363e0aaa91153bafdaba1dcc1024abe4606",
                ),
            "menu/v4_concept_icon_alerts.png" to
                ArtworkExpectation(
                    264,
                    "a9c80df81deffcd909f5278f7826d3f66f3a33c8488a4646d75edbe72306f1a6",
                ),
            "menu/v4_concept_icon_auto_requeue.png" to
                ArtworkExpectation(
                    245,
                    "bcb4fbc1563991c37c375dd635bf528b8f1a531391394b78580fe49da6bd349b",
                ),
            "menu/v4_concept_icon_chat.png" to
                ArtworkExpectation(
                    183,
                    "2787d0d1380847bb1a21aa59488ae9a14d634deeb9f8c9dd2f0d1eef047a0d53",
                ),
            "menu/v4_concept_icon_chat_filter.png" to
                ArtworkExpectation(
                    250,
                    "0958a904153138d4008a1dfcea26ef00a0156ece8347924d4a204118b6319a66",
                ),
            "menu/v4_concept_icon_friend_alerts.png" to
                ArtworkExpectation(
                    264,
                    "a9c80df81deffcd909f5278f7826d3f66f3a33c8488a4646d75edbe72306f1a6",
                ),
            "menu/v4_concept_icon_friend_requests.png" to
                ArtworkExpectation(
                    543,
                    "2b49ed1882c0d280d09fd88ea73aea7acd3377da31f6810eea9dee150b487e8c",
                ),
            "menu/v4_concept_icon_gameplay.png" to
                ArtworkExpectation(
                    251,
                    "7161cb7442c5b552151e24a3d416554576f998ed59f453dd11c08a21b751b761",
                ),
            "menu/v4_concept_icon_general.png" to
                ArtworkExpectation(
                    260,
                    "7bb3ced26ee6fc777b58c1afa2ae002ed14e9a8f974fa61b95d23c5faba7c2af",
                ),
            "menu/v4_concept_icon_global_chat.png" to
                ArtworkExpectation(
                    183,
                    "2787d0d1380847bb1a21aa59488ae9a14d634deeb9f8c9dd2f0d1eef047a0d53",
                ),
            "menu/v4_concept_icon_language.png" to
                ArtworkExpectation(
                    277,
                    "1b66c9919c1eecda180977481c8244c43415ed0ba3945106c276033d6e97fb0d",
                ),
            "menu/v4_concept_icon_match_sound.png" to
                ArtworkExpectation(
                    211,
                    "2de16dfec6ea1ada565e6add7015f2d812a2a9412f68b294a75a77d4b02f7033",
                ),
            "menu/v4_concept_icon_mention_sound.png" to
                ArtworkExpectation(
                    283,
                    "167b29ea6c77234c128d2fb95885709b4e004dc565389d9f082d75d33f9e1380",
                ),
            "menu/v4_concept_icon_particles.png" to
                ArtworkExpectation(
                    256,
                    "a3e6695a52ac7bf94c4e4bda91e3a8d9a6bee552f32c2a6f6326a9d9d2467a50",
                ),
            "menu/v4_concept_icon_party_invites.png" to
                ArtworkExpectation(
                    191,
                    "aa018b97a170c43ab59cb2873abe7c7bd3e05e3cdf907d22300d7576f2468272",
                ),
            "menu/v4_concept_icon_party_voice.png" to
                ArtworkExpectation(
                    260,
                    "4b48ef34db925e47cd36cd201f636a04f824da54af89da820f6220387eaae1ce",
                ),
            "menu/v4_concept_icon_private_messages.png" to
                ArtworkExpectation(
                    183,
                    "2787d0d1380847bb1a21aa59488ae9a14d634deeb9f8c9dd2f0d1eef047a0d53",
                ),
            "menu/v4_concept_icon_region.png" to
                ArtworkExpectation(
                    262,
                    "08377a75166c15f74953f18f2e75e6c19b11658e85ba811f23b6486d8d0a856b",
                ),
            "menu/v4_concept_icon_region_preference.png" to
                ArtworkExpectation(
                    262,
                    "08377a75166c15f74953f18f2e75e6c19b11658e85ba811f23b6486d8d0a856b",
                ),
            "menu/v4_concept_icon_sidebar.png" to
                ArtworkExpectation(
                    197,
                    "19deb7385bfc73f573e3c72dbc26b2a5845d00a6ee0d902ba46b22da6774811e",
                ),
            "menu/v4_concept_icon_social.png" to
                ArtworkExpectation(
                    543,
                    "2b49ed1882c0d280d09fd88ea73aea7acd3377da31f6810eea9dee150b487e8c",
                ),
            "menu/v4_concept_icon_voice.png" to
                ArtworkExpectation(
                    211,
                    "2de16dfec6ea1ada565e6add7015f2d812a2a9412f68b294a75a77d4b02f7033",
                ),
            "menu/v4_concept_icon_voice_hints.png" to
                ArtworkExpectation(
                    177,
                    "936a7feee700c8f7e8b9829bd72215899cb6fc0cbdfcbf754c806671904e2ebf",
                ),
            "menu/v4_concept_language.png" to
                ArtworkExpectation(
                    137,
                    "1e2aa513877e82322d430cdb8274eea77c23c2e768e44be8088a4aa7638a0f78",
                ),
            "menu/v4_concept_language_wide.png" to
                ArtworkExpectation(
                    145,
                    "2f460fb3f5cc2427a16b8c2dee56f439b50c45b42dff809e47d2d3ac8d636404",
                ),
            "menu/v4_concept_language_wide_selected.png" to
                ArtworkExpectation(
                    227,
                    "17f8feec7019109adc7559e2e9745c23253c86d0ae0ed3bdf42c29dad5e655b0",
                ),
            "menu/v4_concept_map_backdrop.png" to
                ArtworkExpectation(
                    111,
                    "556f848baa284826d03d918fa09dd431322ee323856cca484324436bf902399c",
                ),
            "menu/v4_concept_map_backdrop_edge.png" to
                ArtworkExpectation(
                    78,
                    "5b1e58e04fcb4c646aad50953f21c34179e36a939a12a0f95f56b6fb46d6e0a2",
                ),
            "menu/v4_concept_map_de_af_0.png" to
                ArtworkExpectation(
                    2_285,
                    "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87",
                ),
            "menu/v4_concept_map_de_af_1.png" to
                ArtworkExpectation(
                    2_889,
                    "2c5c3ad3cf06a516ba9546b58325538643edb564f0ec145462bcda1e80f9d720",
                ),
            "menu/v4_concept_map_de_af_2.png" to
                ArtworkExpectation(
                    2_659,
                    "2a2efe55969263acd563303292f577e839d9fe04ab5e9fa6cb2c2ac4c061f3ba",
                ),
            "menu/v4_concept_map_de_as_0.png" to
                ArtworkExpectation(
                    2_285,
                    "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87",
                ),
            "menu/v4_concept_map_de_as_1.png" to
                ArtworkExpectation(
                    2_855,
                    "c8d1ab7977bd5211b492e4fd7be98b757b356a5593da32636c2651b38f7fb0b5",
                ),
            "menu/v4_concept_map_de_as_2.png" to
                ArtworkExpectation(
                    2_721,
                    "d25ecb8009a960086afdd159591c46210f5a5e504641193732582596cd669c44",
                ),
            "menu/v4_concept_map_de_auto_0.png" to
                ArtworkExpectation(
                    2_285,
                    "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87",
                ),
            "menu/v4_concept_map_de_auto_1.png" to
                ArtworkExpectation(
                    2_865,
                    "3a801ffc8e6ccdcd3fccf90294e4e164e8e5b8c6c72c5e39f9e8611705ca48ea",
                ),
            "menu/v4_concept_map_de_auto_2.png" to
                ArtworkExpectation(
                    2_659,
                    "2a2efe55969263acd563303292f577e839d9fe04ab5e9fa6cb2c2ac4c061f3ba",
                ),
            "menu/v4_concept_map_de_eu_0.png" to
                ArtworkExpectation(
                    2_285,
                    "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87",
                ),
            "menu/v4_concept_map_de_eu_1.png" to
                ArtworkExpectation(
                    2_900,
                    "3bf751a7e2cfebe712850b66a6764b662a102b40431174e41f0053b240c6a76d",
                ),
            "menu/v4_concept_map_de_eu_2.png" to
                ArtworkExpectation(
                    2_655,
                    "ec0114459c4b11d680b9327e90c8ee89de5c7ce75b81b2d7bac1edb5de1ab698",
                ),
            "menu/v4_concept_map_de_na_0.png" to
                ArtworkExpectation(
                    2_262,
                    "20384b190d0402be79c6e3018737ef22759ec1466d6b6d7f77b84b1150b5acae",
                ),
            "menu/v4_concept_map_de_na_1.png" to
                ArtworkExpectation(
                    2_883,
                    "11dee050e4a5339c015482fbeb29fcac4072761250c17b3255b1c531c33ec573",
                ),
            "menu/v4_concept_map_de_na_2.png" to
                ArtworkExpectation(
                    2_659,
                    "2a2efe55969263acd563303292f577e839d9fe04ab5e9fa6cb2c2ac4c061f3ba",
                ),
            "menu/v4_concept_map_de_oc_0.png" to
                ArtworkExpectation(
                    2_285,
                    "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87",
                ),
            "menu/v4_concept_map_de_oc_1.png" to
                ArtworkExpectation(
                    2_865,
                    "3a801ffc8e6ccdcd3fccf90294e4e164e8e5b8c6c72c5e39f9e8611705ca48ea",
                ),
            "menu/v4_concept_map_de_oc_2.png" to
                ArtworkExpectation(
                    2_714,
                    "54a61848c56a25a4a62b7121db887416ffd5c65719fb06383b553327fc55f021",
                ),
            "menu/v4_concept_map_de_sa_0.png" to
                ArtworkExpectation(
                    2_313,
                    "7482ca1c33d92746af8bb469829f4fa69bee28f2b5ad0421a678094bbc4aa5be",
                ),
            "menu/v4_concept_map_de_sa_1.png" to
                ArtworkExpectation(
                    2_876,
                    "0e9a381a7bf9f0d95eb8b6e89bca839e02641ff9112fc66860a52c43eb3b53ca",
                ),
            "menu/v4_concept_map_de_sa_2.png" to
                ArtworkExpectation(
                    2_659,
                    "2a2efe55969263acd563303292f577e839d9fe04ab5e9fa6cb2c2ac4c061f3ba",
                ),
            "menu/v4_concept_map_en_af_0.png" to
                ArtworkExpectation(
                    2_279,
                    "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056",
                ),
            "menu/v4_concept_map_en_af_1.png" to
                ArtworkExpectation(
                    2_889,
                    "aac6240fc5af201fe34c77e4bd0fdc6ccddb11b129e1711a9bf32602f44bce77",
                ),
            "menu/v4_concept_map_en_af_2.png" to
                ArtworkExpectation(
                    2_638,
                    "ab32a30fd1abd774bf8e79c8050e0a88963902cadc2679b20a2c32647b3e6eb1",
                ),
            "menu/v4_concept_map_en_as_0.png" to
                ArtworkExpectation(
                    2_279,
                    "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056",
                ),
            "menu/v4_concept_map_en_as_1.png" to
                ArtworkExpectation(
                    2_856,
                    "c0115928272001f359aee5d57f38b599fc69345abbcb2d26fb2b201af4027540",
                ),
            "menu/v4_concept_map_en_as_2.png" to
                ArtworkExpectation(
                    2_702,
                    "81e520a7ca7dedcdf11d6f759df44d1191012b258a36e9fd2c5e8bd8f8ef8829",
                ),
            "menu/v4_concept_map_en_auto_0.png" to
                ArtworkExpectation(
                    2_279,
                    "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056",
                ),
            "menu/v4_concept_map_en_auto_1.png" to
                ArtworkExpectation(
                    2_860,
                    "7ab7444e7f8278e6f62accd431c0c4c27f18ec8149452173b0d971ebdb9224cd",
                ),
            "menu/v4_concept_map_en_auto_2.png" to
                ArtworkExpectation(
                    2_638,
                    "ab32a30fd1abd774bf8e79c8050e0a88963902cadc2679b20a2c32647b3e6eb1",
                ),
            "menu/v4_concept_map_en_eu_0.png" to
                ArtworkExpectation(
                    2_279,
                    "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056",
                ),
            "menu/v4_concept_map_en_eu_1.png" to
                ArtworkExpectation(
                    2_900,
                    "81103d46f1c14bf272481e6e27896d1ad36aaf21c710d70a081dd2a6a8bf2364",
                ),
            "menu/v4_concept_map_en_eu_2.png" to
                ArtworkExpectation(
                    2_642,
                    "afa7df3de0f0f2fab2b5b312ce87e3a5c35f1c13ad41a3f75d64845671f62d9d",
                ),
            "menu/v4_concept_map_en_na_0.png" to
                ArtworkExpectation(
                    2_256,
                    "644e75cb7d7d722de2c3b8a4b58e422bcb5eb8a7f42f7fa9bdea09dcaea3a05c",
                ),
            "menu/v4_concept_map_en_na_1.png" to
                ArtworkExpectation(
                    2_882,
                    "b90c1a0cc245f40fb112ec6124bf844a3c37156d8db57e8f0eaf358a8be9fd49",
                ),
            "menu/v4_concept_map_en_na_2.png" to
                ArtworkExpectation(
                    2_638,
                    "ab32a30fd1abd774bf8e79c8050e0a88963902cadc2679b20a2c32647b3e6eb1",
                ),
            "menu/v4_concept_map_en_oc_0.png" to
                ArtworkExpectation(
                    2_279,
                    "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056",
                ),
            "menu/v4_concept_map_en_oc_1.png" to
                ArtworkExpectation(
                    2_860,
                    "7ab7444e7f8278e6f62accd431c0c4c27f18ec8149452173b0d971ebdb9224cd",
                ),
            "menu/v4_concept_map_en_oc_2.png" to
                ArtworkExpectation(
                    2_694,
                    "a3b4b4a3b72caaff0cf4dc19bfc5d1a830f64551adb487d3ff704adb6f5b9f02",
                ),
            "menu/v4_concept_map_en_sa_0.png" to
                ArtworkExpectation(
                    2_296,
                    "477f6561a3fa9ef480b95b746632353d0f7445ef9592916dc7c6ed2a67748fce",
                ),
            "menu/v4_concept_map_en_sa_1.png" to
                ArtworkExpectation(
                    2_879,
                    "6c81fe461ad2b20c2f0cb3eda91a55edc4154c1569ae410f70cb00cc31e6ec91",
                ),
            "menu/v4_concept_map_en_sa_2.png" to
                ArtworkExpectation(
                    2_638,
                    "ab32a30fd1abd774bf8e79c8050e0a88963902cadc2679b20a2c32647b3e6eb1",
                ),
            "menu/v4_concept_map_es_af_0.png" to
                ArtworkExpectation(
                    2_280,
                    "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd",
                ),
            "menu/v4_concept_map_es_af_1.png" to
                ArtworkExpectation(
                    2_891,
                    "013ff55b8054069d56a1167b8ae712a815ebed4a72d6ae8cf131882ce54793f9",
                ),
            "menu/v4_concept_map_es_af_2.png" to
                ArtworkExpectation(
                    2_644,
                    "0d2f7b6924f7175a9f64399a6836a013e8502c5fe8ab007232869b8b4c3d6067",
                ),
            "menu/v4_concept_map_es_as_0.png" to
                ArtworkExpectation(
                    2_280,
                    "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd",
                ),
            "menu/v4_concept_map_es_as_1.png" to
                ArtworkExpectation(
                    2_867,
                    "5b2b6617d1c4b403d6f55abf24de58d41c278f0b313b6696cfc543b29040f779",
                ),
            "menu/v4_concept_map_es_as_2.png" to
                ArtworkExpectation(
                    2_711,
                    "d4fc15fdff5a332d27810ceebab1198a3b0c6fe168fc0fc4e48cb3f172651b3a",
                ),
            "menu/v4_concept_map_es_auto_0.png" to
                ArtworkExpectation(
                    2_280,
                    "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd",
                ),
            "menu/v4_concept_map_es_auto_1.png" to
                ArtworkExpectation(
                    2_867,
                    "998c3a1c2ad5d4d181b749d74de063bc442f5bfe60bc62c3c35372d555be582d",
                ),
            "menu/v4_concept_map_es_auto_2.png" to
                ArtworkExpectation(
                    2_644,
                    "0d2f7b6924f7175a9f64399a6836a013e8502c5fe8ab007232869b8b4c3d6067",
                ),
            "menu/v4_concept_map_es_eu_0.png" to
                ArtworkExpectation(
                    2_280,
                    "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd",
                ),
            "menu/v4_concept_map_es_eu_1.png" to
                ArtworkExpectation(
                    2_905,
                    "d35c93790e06ff4c1c27323e73ea59a688ae567f30f96ae398c92fe0e0895990",
                ),
            "menu/v4_concept_map_es_eu_2.png" to
                ArtworkExpectation(
                    2_648,
                    "336d54a87f148bf8fede9062c90a832e9d3ffff0945a11c0c7489fc8e0a408c2",
                ),
            "menu/v4_concept_map_es_na_0.png" to
                ArtworkExpectation(
                    2_256,
                    "fbb572d766fd60e5ae17bb1a03543d3ee2327e05c120607657e263779815f8f3",
                ),
            "menu/v4_concept_map_es_na_1.png" to
                ArtworkExpectation(
                    2_890,
                    "5759fb601305a94ecdfb33c5c918e42ac1f9aba45b7b4b9d10e6e3dd3bdf10f6",
                ),
            "menu/v4_concept_map_es_na_2.png" to
                ArtworkExpectation(
                    2_644,
                    "0d2f7b6924f7175a9f64399a6836a013e8502c5fe8ab007232869b8b4c3d6067",
                ),
            "menu/v4_concept_map_es_oc_0.png" to
                ArtworkExpectation(
                    2_280,
                    "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd",
                ),
            "menu/v4_concept_map_es_oc_1.png" to
                ArtworkExpectation(
                    2_867,
                    "998c3a1c2ad5d4d181b749d74de063bc442f5bfe60bc62c3c35372d555be582d",
                ),
            "menu/v4_concept_map_es_oc_2.png" to
                ArtworkExpectation(
                    2_698,
                    "ae217510c398cfb7287f0be7d083adaa7313575fb2af8048c3dfdc7cf72f8c7e",
                ),
            "menu/v4_concept_map_es_sa_0.png" to
                ArtworkExpectation(
                    2_306,
                    "afa0012937fbae1048eebc4aeb176d7ea827a367801078e34b8d9f88ef59e0be",
                ),
            "menu/v4_concept_map_es_sa_1.png" to
                ArtworkExpectation(
                    2_879,
                    "9623c77907866ef017ef75f9e6a2b2797b566c23fafd9deac0fe54d9bf12969b",
                ),
            "menu/v4_concept_map_es_sa_2.png" to
                ArtworkExpectation(
                    2_644,
                    "0d2f7b6924f7175a9f64399a6836a013e8502c5fe8ab007232869b8b4c3d6067",
                ),
            "menu/v4_concept_map_fr_af_0.png" to
                ArtworkExpectation(
                    2_283,
                    "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150",
                ),
            "menu/v4_concept_map_fr_af_1.png" to
                ArtworkExpectation(
                    2_900,
                    "bb5dec9f4521132e1ed5377538a95fdd94ba970323ea6e25c9ebfb82a2f85798",
                ),
            "menu/v4_concept_map_fr_af_2.png" to
                ArtworkExpectation(
                    2_646,
                    "b953aa4356bb0ae8a63ff7222d708a8968d4e393436a5bafee900fc898b3decd",
                ),
            "menu/v4_concept_map_fr_as_0.png" to
                ArtworkExpectation(
                    2_283,
                    "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150",
                ),
            "menu/v4_concept_map_fr_as_1.png" to
                ArtworkExpectation(
                    2_873,
                    "395145b8078a41a01cf5fdbfa0e99f57a50c9a4e5f384e3e91d2079b0e2e925b",
                ),
            "menu/v4_concept_map_fr_as_2.png" to
                ArtworkExpectation(
                    2_706,
                    "0773f3df2108601867d7f117fe24663dc9bf7f8535dd6ccde82cbddabb85ad75",
                ),
            "menu/v4_concept_map_fr_auto_0.png" to
                ArtworkExpectation(
                    2_283,
                    "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150",
                ),
            "menu/v4_concept_map_fr_auto_1.png" to
                ArtworkExpectation(
                    2_877,
                    "ff14db42574c7a28444f12a419b274d536216ab22814ae19f2ba9d1840a1e265",
                ),
            "menu/v4_concept_map_fr_auto_2.png" to
                ArtworkExpectation(
                    2_646,
                    "b953aa4356bb0ae8a63ff7222d708a8968d4e393436a5bafee900fc898b3decd",
                ),
            "menu/v4_concept_map_fr_eu_0.png" to
                ArtworkExpectation(
                    2_283,
                    "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150",
                ),
            "menu/v4_concept_map_fr_eu_1.png" to
                ArtworkExpectation(
                    2_913,
                    "51613a4bfa592a092c580f40d76dfba392e8e8e38a65e168054a81de36521bac",
                ),
            "menu/v4_concept_map_fr_eu_2.png" to
                ArtworkExpectation(
                    2_649,
                    "de81d59af0e60882bf367cdf2d6fe467a6dbe0941cc7a95a69a60ff46cda1ae1",
                ),
            "menu/v4_concept_map_fr_na_0.png" to
                ArtworkExpectation(
                    2_253,
                    "6261429d8d2952467e82a01fb4d6836822e843363d3b49c151834cf11cb51418",
                ),
            "menu/v4_concept_map_fr_na_1.png" to
                ArtworkExpectation(
                    2_895,
                    "8d5536247a1e98de97e86385565c35d9a0a58d6dd5060056b8921a0736dc59b1",
                ),
            "menu/v4_concept_map_fr_na_2.png" to
                ArtworkExpectation(
                    2_646,
                    "b953aa4356bb0ae8a63ff7222d708a8968d4e393436a5bafee900fc898b3decd",
                ),
            "menu/v4_concept_map_fr_oc_0.png" to
                ArtworkExpectation(
                    2_283,
                    "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150",
                ),
            "menu/v4_concept_map_fr_oc_1.png" to
                ArtworkExpectation(
                    2_877,
                    "ff14db42574c7a28444f12a419b274d536216ab22814ae19f2ba9d1840a1e265",
                ),
            "menu/v4_concept_map_fr_oc_2.png" to
                ArtworkExpectation(
                    2_702,
                    "ebaf5be4a076e7e26c81d64202007545bfd35c35fe957c75a341e27b2b211d86",
                ),
            "menu/v4_concept_map_fr_sa_0.png" to
                ArtworkExpectation(
                    2_308,
                    "8364b457288cb8d370c46b21672cfbd7d7f523f36d4afbe2e2b20ecb3fa75ed5",
                ),
            "menu/v4_concept_map_fr_sa_1.png" to
                ArtworkExpectation(
                    2_885,
                    "ecda933e793eba33a1c5791bda3bea86bc79dba64ad64efdf4bad674109f412d",
                ),
            "menu/v4_concept_map_fr_sa_2.png" to
                ArtworkExpectation(
                    2_646,
                    "b953aa4356bb0ae8a63ff7222d708a8968d4e393436a5bafee900fc898b3decd",
                ),
            "menu/v4_concept_popup_body.png" to
                ArtworkExpectation(
                    113,
                    "8b38ce758845c5ed53924a36901f07f26ea9f8db829b5b73ee2c394c3796f471",
                ),
            "menu/v4_concept_popup_body_edge.png" to
                ArtworkExpectation(
                    79,
                    "e73750ac09d60bca27de9deb6398b5b6ca73fdf77e19632d229e9ee64537fdcd",
                ),
            "menu/v4_dim.png" to
                ArtworkExpectation(
                    95,
                    "ecb29685fafc60c9143b569239984b389b32c1af1425856c8065d1770d056694",
                ),
            "menu/v4_dim_edge.png" to
                ArtworkExpectation(
                    73,
                    "bacdb87530186d004ec4fa6ce712d221c24d53124755626dad9eb04faaa7d93e",
                ),
            "menu/v4_frame_bottom.png" to
                ArtworkExpectation(
                    93,
                    "4c267edabddafdd43dc387fcc2298151cc5312bc481c08c4e1d413a3dadc4203",
                ),
            "menu/v4_frame_bottom_edge.png" to
                ArtworkExpectation(
                    80,
                    "fb5de049368414d36bd6961b0438d6cbfe175cca2806b9aa8d7f944aef126539",
                ),
            "menu/v4_frame_fill.png" to
                ArtworkExpectation(
                    80,
                    "61120ca7972bbc699bcfc6fd164b59fbf1ce11fdbb72030136b822d515bb9ca0",
                ),
            "menu/v4_frame_fill_edge.png" to
                ArtworkExpectation(
                    73,
                    "7b6f2e34f4fbe9a73bfac2a87cc3545cf20a07af1c3f263cc3377d50b69309bc",
                ),
            "menu/v4_frame_fill_tall.png" to
                ArtworkExpectation(
                    86,
                    "667dcb5cc6c3fe5f20ff5a0a31a3d2bb7cb08aa782c36d55da6d3574c86dcde2",
                ),
            "menu/v4_frame_fill_tall_edge.png" to
                ArtworkExpectation(
                    73,
                    "500712b751e3afe966d7fcdae64dc0e73c472672c2e41b717ce8752ce77b41b6",
                ),
            "menu/v4_frame_left.png" to
                ArtworkExpectation(
                    75,
                    "8be38ce972f6d72196c34584f6b8cac7deb28c39a2b9045ca14c093f92fe3ef2",
                ),
            "menu/v4_frame_right.png" to
                ArtworkExpectation(
                    79,
                    "bbc7af59723d865c7086fdfe6fa8192971c9906ae64cd19bf0a89088855f5ecc",
                ),
            "menu/v4_frame_top.png" to
                ArtworkExpectation(
                    86,
                    "1af701eb1d18f8b98871b6e3eec14a2ceb197de3b83877c0b165aa38694a0b4c",
                ),
            "menu/v4_frame_top_edge.png" to
                ArtworkExpectation(
                    80,
                    "25719dcee3294ff6eb17da2f99c8291ec8b098d2e243a8aefef0c641d7f670ac",
                ),
            "menu/v4_header.png" to
                ArtworkExpectation(
                    80,
                    "aaf1e10ab638fe663aa62b08282c9a71ed46b9d5e34cb26fe72225c59f9c778c",
                ),
            "menu/v4_header_edge.png" to
                ArtworkExpectation(
                    73,
                    "43e9ff3466ffa4f5c599e9473d9c460845e25d3c8f9d985de8ed369bd67cb707",
                ),
            "menu/v4_header_tall.png" to
                ArtworkExpectation(
                    85,
                    "30c12cc0748cc23180b6568e01a06de97b706bda55c844bb194c6c176189e8b3",
                ),
            "menu/v4_header_tall_edge.png" to
                ArtworkExpectation(
                    73,
                    "1d0c7f6c1fd03bac9dcf8fbb0060e816c59514e00c269766ff410bc8313f2751",
                ),
            "menu/v4_icon_alerts.png" to
                ArtworkExpectation(
                    222,
                    "d88320d109e733beea1c16d9a358bce5ead6fdd773eb5929bfbd67ebde22ace4",
                ),
            "menu/v4_icon_auto_requeue.png" to
                ArtworkExpectation(
                    207,
                    "b372eabb6f38565415e00d46e8687c7d1bff9ae92ea835d7f03403120731718c",
                ),
            "menu/v4_icon_chat.png" to
                ArtworkExpectation(
                    154,
                    "2636b1a1ec7c478c8054da8fea78c6ac60b4842428ae32bbfe44f0106e201e2a",
                ),
            "menu/v4_icon_chat_filter.png" to
                ArtworkExpectation(
                    206,
                    "5f69ae689c92e8af8adbb46cad966dc165c0248b1c2848a11199dd3bdb23b2df",
                ),
            "menu/v4_icon_friend_alerts.png" to
                ArtworkExpectation(
                    222,
                    "d88320d109e733beea1c16d9a358bce5ead6fdd773eb5929bfbd67ebde22ace4",
                ),
            "menu/v4_icon_friend_requests.png" to
                ArtworkExpectation(
                    485,
                    "46e5d4d6cc55326e43b3804cff94871a783f6162a89b2f7eb5b90a2d51073224",
                ),
            "menu/v4_icon_gameplay.png" to
                ArtworkExpectation(
                    210,
                    "47314b301d2897315ac0696728d793abbb585617b35e42b7786ffd1183681811",
                ),
            "menu/v4_icon_general.png" to
                ArtworkExpectation(
                    221,
                    "b00e229090b256281c8ffa6a5e4cc659ebe264cb5526820a3bf105d288fe1062",
                ),
            "menu/v4_icon_global_chat.png" to
                ArtworkExpectation(
                    154,
                    "2636b1a1ec7c478c8054da8fea78c6ac60b4842428ae32bbfe44f0106e201e2a",
                ),
            "menu/v4_icon_language.png" to
                ArtworkExpectation(
                    237,
                    "9d43723fa589549b9c2517bdaf81ac793f62406e5ba4d64916ecf3a120f8d12a",
                ),
            "menu/v4_icon_match_sound.png" to
                ArtworkExpectation(
                    162,
                    "a21ab9c98640ae79febe06a7f546ab7bb4e2cc46e3dd034d6910cc76a6cc1463",
                ),
            "menu/v4_icon_mention_sound.png" to
                ArtworkExpectation(
                    231,
                    "783846380f7cd954e0ad73832eb96e339e480eb85d15a7a19063e03787615e2e",
                ),
            "menu/v4_icon_particles.png" to
                ArtworkExpectation(
                    208,
                    "0a03f66667212f65108ab68446fa005f2427fe66a3b69e584b7b4bbd45fc3c25",
                ),
            "menu/v4_icon_party_invites.png" to
                ArtworkExpectation(
                    169,
                    "ada75e5483497e781a3d01bc7275409fc4f9527618393fc2a26bb93532ad674f",
                ),
            "menu/v4_icon_party_voice.png" to
                ArtworkExpectation(
                    222,
                    "32f2f0f5fa366d66b5d071d8c369a855c99668d047ae6ceddf674cc6ed6a6af6",
                ),
            "menu/v4_icon_private_messages.png" to
                ArtworkExpectation(
                    154,
                    "2636b1a1ec7c478c8054da8fea78c6ac60b4842428ae32bbfe44f0106e201e2a",
                ),
            "menu/v4_icon_region.png" to
                ArtworkExpectation(
                    218,
                    "669fa35facfbb928829df45cc25d0d5300b56f4b009ba9d975514db4fe83ae28",
                ),
            "menu/v4_icon_region_preference.png" to
                ArtworkExpectation(
                    218,
                    "669fa35facfbb928829df45cc25d0d5300b56f4b009ba9d975514db4fe83ae28",
                ),
            "menu/v4_icon_sidebar.png" to
                ArtworkExpectation(
                    160,
                    "a4b87647743fcec1a97d4c477f513b98e4685083bd7789ee5f2a7fdd83db2839",
                ),
            "menu/v4_icon_social.png" to
                ArtworkExpectation(
                    485,
                    "46e5d4d6cc55326e43b3804cff94871a783f6162a89b2f7eb5b90a2d51073224",
                ),
            "menu/v4_icon_voice.png" to
                ArtworkExpectation(
                    162,
                    "a21ab9c98640ae79febe06a7f546ab7bb4e2cc46e3dd034d6910cc76a6cc1463",
                ),
            "menu/v4_icon_voice_hints.png" to
                ArtworkExpectation(
                    162,
                    "a21ab9c98640ae79febe06a7f546ab7bb4e2cc46e3dd034d6910cc76a6cc1463",
                ),
            "menu/v4_inventory_bottom_left.png" to
                ArtworkExpectation(
                    101,
                    "941a1a1416ae0851e78ea1f6110038cea0eef71ba457e86b9b2e83482294826b",
                ),
            "menu/v4_inventory_bottom_right.png" to
                ArtworkExpectation(
                    105,
                    "f8997f3e586d0d0dc143c2f3e320643b03954292f5ce1b3d891fd0e516786efe",
                ),
            "menu/v4_inventory_top_left.png" to
                ArtworkExpectation(
                    93,
                    "f53befb243b7e79271db0daf530350cbc122406e8ded959bcc0af9a6b25bb9de",
                ),
            "menu/v4_inventory_top_right.png" to
                ArtworkExpectation(
                    102,
                    "502d8ca507e982aa625657cc8a2ec0a48c8dbbcbda8bab415eabbfb90074216e",
                ),
            "menu/v4_language_chevron.png" to
                ArtworkExpectation(
                    83,
                    "ba50b2df56c6b97e006d397a69730f3cab3352fa372b2cd1e24a477967009840",
                ),
            "menu/v4_language_option.png" to
                ArtworkExpectation(
                    138,
                    "9e55b38bf3f44e11e01a26225a46bd0b26d5c402878591dd77b4d4555c95dc54",
                ),
            "menu/v4_language_selected.png" to
                ArtworkExpectation(
                    216,
                    "021122f61c6c0bfd2acd723ab3132ae9e264f60daf2e1ad2b5686f923d4bc54b",
                ),
            "menu/v4_language_wide.png" to
                ArtworkExpectation(
                    145,
                    "f2dd69268432fc8f1a3648ffe99099d4a8742905fa8fc86605eeeee788308e1f",
                ),
            "menu/v4_language_wide_selected.png" to
                ArtworkExpectation(
                    225,
                    "e96086f3c1721fc140f4903b359c58c60dba57506479a9b268caa51387aae824",
                ),
            "menu/v4_map_backdrop.png" to
                ArtworkExpectation(
                    110,
                    "746324d50f5fc0296d1541928a63a9fceccb67d2d5f8f621493a2e8c382950dc",
                ),
            "menu/v4_map_backdrop_edge.png" to
                ArtworkExpectation(
                    77,
                    "f7a03a8a40a6a0c4cffea0d70338eaa0f84bf2fa319fae56cce79ebbcb7d2369",
                ),
            "menu/v4_material_close.png" to
                ArtworkExpectation(
                    400,
                    "5fcbd142ebb2a36d25f9511ceb39d93822a1f41a695fdde20df21d568ba3c21e",
                ),
            "menu/v4_material_header.png" to
                ArtworkExpectation(
                    185,
                    "8b7563d6a258f9be2df77da9ea9391c8664f7e4d30ae9b5718095cb85b9dee4e",
                ),
            "menu/v4_material_header_edge.png" to
                ArtworkExpectation(
                    103,
                    "15e2bc15d36536377a837ecb2371722954c4afb9ad5555630091fdd174df3c6d",
                ),
            "menu/v4_material_language.png" to
                ArtworkExpectation(
                    1_258,
                    "6c0ea981c7000725a654dacdc3c178a22e795e9d1a1dd2fe22d91f41b547ebb8",
                ),
            "menu/v4_material_language_medium.png" to
                ArtworkExpectation(
                    1_577,
                    "0de9a6271f73d56ff7001928e91d442dda9b622ca2e3d5003cb8dcc1dc05dad8",
                ),
            "menu/v4_material_language_wide.png" to
                ArtworkExpectation(
                    1_778,
                    "de08e25c06d0d91078c20c5c19c972d5623f6a117fd5a013a77a25428e4213be",
                ),
            "menu/v4_material_mode_automatic.png" to
                ArtworkExpectation(
                    2_206,
                    "9517b0b8ecf8976f4d97b7fe90bcfc06c97075da8da0486e6a0de4182a3f43a6",
                ),
            "menu/v4_material_mode_manual.png" to
                ArtworkExpectation(
                    2_214,
                    "92aed76e45fb328cd12e0886e86a3392f545bc0d5892e239057e7aabfcc622c2",
                ),
            "menu/v4_material_popup_header.png" to
                ArtworkExpectation(
                    185,
                    "7fb8e0f2ba8f4584f1c691c4b69b9af7e78434367a7ac1b00e6fd85797344f35",
                ),
            "menu/v4_material_popup_header_edge.png" to
                ArtworkExpectation(
                    103,
                    "5263325daf0b71f891b31dc6284b8c1ce35d3cd3e7947cf7bea7fc5d2390d6d1",
                ),
            "menu/v4_material_popup_option.png" to
                ArtworkExpectation(
                    2_249,
                    "f9f6939e09a794d21f5b98b3b05f12e1689bd73c9819a767bdc985e9f09a51e2",
                ),
            "menu/v4_material_popup_selected.png" to
                ArtworkExpectation(
                    2_301,
                    "ba010df45f7d66d6ddd1a7cebc06095a394e69e08b2d3c6dd936503f1eaf5db6",
                ),
            "menu/v4_material_tab.png" to
                ArtworkExpectation(
                    740,
                    "cf78ee39253fa5035e43c14cb37e154799beea43a3fb3044c84310e8dea9ea54",
                ),
            "menu/v4_material_tab_selected.png" to
                ArtworkExpectation(
                    767,
                    "e80a1700f4bd01716275ffdc6054cbc5379cf5f010f4ee0f58454f1dc25e3f0c",
                ),
            "menu/v4_material_tab_short.png" to
                ArtworkExpectation(
                    689,
                    "95283d8fe04156d582906b6002cc29e46cbefc85253013cd1d7703af24485244",
                ),
            "menu/v4_material_tab_short_selected.png" to
                ArtworkExpectation(
                    718,
                    "e8a0186f79ee0c6b878dce7209d56568768a71d4c162504ba899de9479ed9a74",
                ),
            "menu/v4_material_tab_square32.png" to
                ArtworkExpectation(
                    640,
                    "6c3f5af268f3b26966ef65243648fe90406d0df0a2d6db9fd621901121a886c9",
                ),
            "menu/v4_material_tab_square32_selected.png" to
                ArtworkExpectation(
                    651,
                    "5c4df17da89579d9865d82d167906f39d7ca0880462172fd621f5e792ca0a4d0",
                ),
            "menu/v4_material_top.png" to
                ArtworkExpectation(
                    144,
                    "c7a19e07c4d70da18a3693ec8eac564c0ce284eafe3e97afefebe38639a97aea",
                ),
            "menu/v4_material_top_edge.png" to
                ArtworkExpectation(
                    91,
                    "3edf9b6fb8117c3d2ffc8667eab7f128deab3f4d881ee2eca58ee37bbd55f512",
                ),
            "menu/v4_material_top_left.png" to
                ArtworkExpectation(
                    138,
                    "2ce5b7921966473e94f59f5d8546cd7607cc98532020b7b4aac9559e04c7b4b0",
                ),
            "menu/v4_material_top_right.png" to
                ArtworkExpectation(
                    146,
                    "87656903ec14fa9782eb3c501cb8e0bf9becf075c868f4909761ea0f701e5edd",
                ),
            "menu/v4_mode_automatic.png" to
                ArtworkExpectation(
                    159,
                    "16660b61694493262ecdbd5e475bd8f6532611295330aecb282eedbaaa0f1fe9",
                ),
            "menu/v4_mode_check.png" to
                ArtworkExpectation(
                    113,
                    "9e4860d45bdbad06a0113da2da9de06381bb330adab46c84d8459d0b47c08e0e",
                ),
            "menu/v4_mode_manual.png" to
                ArtworkExpectation(
                    159,
                    "834a453f615ecf0a9f0baba55d26615d51b930a59977f8569f2018a1b02944ba",
                ),
            "menu/v4_padded_card_108.png" to
                ArtworkExpectation(
                    111,
                    "4aa92d49d0fc6c607f3f01559a6c2c2d32d19f53b702f0310b2ca338666e0439",
                ),
            "menu/v4_padded_card_108_edge.png" to
                ArtworkExpectation(
                    81,
                    "36dc0ea315bfdd0ac22d46072330370afeb8444e4193862ab66f909ac9c0b0c1",
                ),
            "menu/v4_padded_card_117.png" to
                ArtworkExpectation(
                    112,
                    "86c0dcd9f206b2d09fbb0cb5fa9ab9ceec00342f12fb60d410222a782c2896a0",
                ),
            "menu/v4_padded_card_117_edge.png" to
                ArtworkExpectation(
                    82,
                    "3ca4e50b5ac8d69c3eb7ae76febd5ac57a231d1ef19df1f1b57f4be217763527",
                ),
            "menu/v4_padded_card_126.png" to
                ArtworkExpectation(
                    113,
                    "652fdd07cfce7513c26b5e2ba25697b9daa36fb98b4699727fd64bbf8b33d707",
                ),
            "menu/v4_padded_card_126_edge.png" to
                ArtworkExpectation(
                    82,
                    "d0d10852125b8ac451b5dc4b7cdc968e5d2715dc162b57b1d1716b744c0a31f1",
                ),
            "menu/v4_padded_card_135.png" to
                ArtworkExpectation(
                    116,
                    "fd56b48339048f5cef1732c3c4035d4df392ebddbe448a35628054573b5b8404",
                ),
            "menu/v4_padded_card_135_edge.png" to
                ArtworkExpectation(
                    82,
                    "8b10be74cb35d576b46e82932fad6662077914215ef7cca55bda8e00ccdeee3f",
                ),
            "menu/v4_padded_card_144.png" to
                ArtworkExpectation(
                    115,
                    "7ac2534994761f579bdaddf7b82c193c8a6c103884be3b46a729491c799028bf",
                ),
            "menu/v4_padded_card_144_edge.png" to
                ArtworkExpectation(
                    82,
                    "d32af94ed44f4ac35b80da90af2d666a8d36420bdd9cea3d8aa09b2aab5afc32",
                ),
            "menu/v4_padded_card_153.png" to
                ArtworkExpectation(
                    116,
                    "8519ff79c2e8053ef71132186361a1da316f4788410a10895140dcfde1c4009f",
                ),
            "menu/v4_padded_card_153_edge.png" to
                ArtworkExpectation(
                    82,
                    "56117fbe115bc83263d1aca3ba3e98ae26c976a4453fc85ea0f4943b6084029d",
                ),
            "menu/v4_padded_card_162.png" to
                ArtworkExpectation(
                    118,
                    "025c523656fb7d732e29e0da903da2050fa9752e833c3ae16980923b37f5bcc3",
                ),
            "menu/v4_padded_card_162_edge.png" to
                ArtworkExpectation(
                    83,
                    "a36fb44dc5f75362ebd7e75ba246f556fb847d0f5c2c6ffa52f8bc77b4ae1752",
                ),
            "menu/v4_padded_card_171.png" to
                ArtworkExpectation(
                    119,
                    "59d94a92d7c0063d4d559978b357256420886bbf4091abc5b6eb055debc4ff87",
                ),
            "menu/v4_padded_card_171_edge.png" to
                ArtworkExpectation(
                    84,
                    "c1cc5e8f5b2aba69702b466b2b27a0b8b1edefb447970be6db2e07eb911f3942",
                ),
            "menu/v4_padded_card_180.png" to
                ArtworkExpectation(
                    119,
                    "ac4a78485f0e72f4b41d5d5d23a4e783a6ecb75a5ce5fef66f632156376ba3f9",
                ),
            "menu/v4_padded_card_180_edge.png" to
                ArtworkExpectation(
                    84,
                    "b05584e1736a91bb2611dec492b562e7f348ac106de498f41f965c55cf51a2a9",
                ),
            "menu/v4_padded_card_189.png" to
                ArtworkExpectation(
                    121,
                    "4e5067c10da8ac9c93d0dd277c8f4c74796f20f72b02ec3a1ffd5fc393db85ea",
                ),
            "menu/v4_padded_card_189_edge.png" to
                ArtworkExpectation(
                    84,
                    "3a2b615bd1d396a6672c4db4dde2169f615afd0be6ab2058677db03af3f2ab5f",
                ),
            "menu/v4_padded_card_198.png" to
                ArtworkExpectation(
                    122,
                    "8b8a5a02c13e91d4ad7cd0e69ff957fe75b247cc29f932d54fb4ce497ed5c962",
                ),
            "menu/v4_padded_card_198_edge.png" to
                ArtworkExpectation(
                    84,
                    "e5b9db7396026f39d6d44039a5af8d5c4a3589cf3e0690ab3c68cb99f57b457b",
                ),
            "menu/v4_padded_card_207.png" to
                ArtworkExpectation(
                    122,
                    "ec4ea162a7c6538b885309f44fa5ab528b0631d2c86fb52aeed73fcfb17176a5",
                ),
            "menu/v4_padded_card_207_edge.png" to
                ArtworkExpectation(
                    84,
                    "d04b0e1d43f0190c026df36a4a912595980f7f7a2fed725b62ce7c887c229974",
                ),
            "menu/v4_padded_card_216.png" to
                ArtworkExpectation(
                    123,
                    "96b55d1e298d7beb48f5f3a070d95ae03cc1d32da66938b672a2c65d6a9050bd",
                ),
            "menu/v4_padded_card_216_edge.png" to
                ArtworkExpectation(
                    85,
                    "346a0085bf6f24f68ed9dc2644c106a9aba5f37c1dace48255a527381ed15d9f",
                ),
            "menu/v4_padded_card_225.png" to
                ArtworkExpectation(
                    125,
                    "e34aeac11e102301ab47889f83fc01600dddd1217e935d2b844d039c20e7a12b",
                ),
            "menu/v4_padded_card_225_edge.png" to
                ArtworkExpectation(
                    85,
                    "403ee6ed0e5a45812a599033f0911ddea373606aafd1b52f77ef61ca636ec92b",
                ),
            "menu/v4_padded_card_234.png" to
                ArtworkExpectation(
                    127,
                    "85daf8e7d69e668cac502a70e9b06f9487775fd5e547cb99f508190cdbb30160",
                ),
            "menu/v4_padded_card_234_edge.png" to
                ArtworkExpectation(
                    86,
                    "ba91c1fc6172abb2b518bf45668ae5db7a5378a1e9fce0040703b2e5cc3ad52e",
                ),
            "menu/v4_padded_card_243.png" to
                ArtworkExpectation(
                    127,
                    "8d2b31829b2e17d5df36fca2189d0b4c5c5e69d01138b4cd65603a63eece5106",
                ),
            "menu/v4_padded_card_243_edge.png" to
                ArtworkExpectation(
                    86,
                    "1ac806ad58d559d1f36d11afcd5718498cb86834d2c6de9b7b5d246d8c9a2358",
                ),
            "menu/v4_padded_card_252.png" to
                ArtworkExpectation(
                    128,
                    "da7949ed53ad2b1df8401446ef957c5b79cb2a955894e2836581eec1668b9be5",
                ),
            "menu/v4_padded_card_252_edge.png" to
                ArtworkExpectation(
                    86,
                    "eeb368d978c1f271bfc5fea2ac8256474d8e6e05fe97c25d653dd16967a37bde",
                ),
            "menu/v4_padded_card_36.png" to
                ArtworkExpectation(
                    97,
                    "6de9a580e2a56c5931f9850e5f2ff67f0d9219a911280d61ddcbf9c16b0aaecd",
                ),
            "menu/v4_padded_card_36_edge.png" to
                ArtworkExpectation(
                    79,
                    "f0e2adeee32154c93253d1ac7247e363e0aaa91153bafdaba1dcc1024abe4606",
                ),
            "menu/v4_padded_card_45.png" to
                ArtworkExpectation(
                    99,
                    "3f95ce3436050600a93b077ca329a168b4389abbcf8f64d22777958522973885",
                ),
            "menu/v4_padded_card_45_edge.png" to
                ArtworkExpectation(
                    79,
                    "77309ff1cc71531dbe9f655d35cda2a67215bc9339144069282da9b050eaabcf",
                ),
            "menu/v4_padded_card_54.png" to
                ArtworkExpectation(
                    101,
                    "85b7087e1312ad2596090ca9c616a19ec9b55554b8648f98eaab0104fe7719ad",
                ),
            "menu/v4_padded_card_54_edge.png" to
                ArtworkExpectation(
                    79,
                    "dd48670e7f64b74dd7f924c2c7b1d3775528da617520ba7b95520ac50f9ef7b5",
                ),
            "menu/v4_padded_card_63.png" to
                ArtworkExpectation(
                    105,
                    "9c98f9550d2959c7d8155f64fb4fa638a4dc836ae3e6d80512eaaf13604d68c4",
                ),
            "menu/v4_padded_card_63_edge.png" to
                ArtworkExpectation(
                    80,
                    "c85ed439cd1166a2de9df61fcc0f2950b7c063046d275e2ccbbefa3ad262e7d0",
                ),
            "menu/v4_padded_card_72.png" to
                ArtworkExpectation(
                    107,
                    "30b9c0a65ff24086cc5c47b382b092ce4c676a1a7de264e120301ccec9b442ac",
                ),
            "menu/v4_padded_card_72_edge.png" to
                ArtworkExpectation(
                    80,
                    "ffb4bc94beeb9ec805eb66cfa9bf7e90822919d05554c31b07394e3c2a1b4831",
                ),
            "menu/v4_padded_card_81.png" to
                ArtworkExpectation(
                    108,
                    "d7554d5e0bde70c2d145cd931ca5e3381a757e7f34b05bfd2c29ada010b6dbe3",
                ),
            "menu/v4_padded_card_81_edge.png" to
                ArtworkExpectation(
                    80,
                    "11f2124ff26b0cac584cbdaaf5b8ad7a73a9de547943bc2a505923a8aed96c27",
                ),
            "menu/v4_padded_card_90.png" to
                ArtworkExpectation(
                    109,
                    "f9e7c709f13f6178809fe0739603b3ad1f6202495f917ca5353f35b25921bae3",
                ),
            "menu/v4_padded_card_90_edge.png" to
                ArtworkExpectation(
                    81,
                    "efa35bd4496a420122d675512a3762722bd806aeeba459c6925998756de58c1a",
                ),
            "menu/v4_padded_card_99.png" to
                ArtworkExpectation(
                    111,
                    "1d050828911501232479f23ebb2b9bed2057833bcb54359329e292760b838489",
                ),
            "menu/v4_padded_card_99_edge.png" to
                ArtworkExpectation(
                    81,
                    "341adf6a0fb7d7449e1fb59565fbe83dc6e1042524881d1054c7bc9272478b4c",
                ),
            "menu/v4_padded_card_band.png" to
                ArtworkExpectation(
                    80,
                    "117fae28ead7f9c57a71c4dec44eaccf7416f553f0640bbc3bde6530ed2e9e07",
                ),
            "menu/v4_padded_card_band_edge.png" to
                ArtworkExpectation(
                    73,
                    "c1e17eeb97ad3c84c8bf4ae28784588a6a6baafde8bf674fb4b226328e984562",
                ),
            "menu/v4_tab.png" to
                ArtworkExpectation(
                    129,
                    "fb7b490ae8f0ed4f408be7e0a8a98188493ceebb7e097f4ac55656e23aa46662",
                ),
            "menu/v4_tab_selected.png" to
                ArtworkExpectation(
                    132,
                    "aa85c7dbc193c5ee094ff754e7a4e1a8af916416759214e31f0b977ca633f725",
                ),
            "menu/v4_vanilla_toggle_off.png" to
                ArtworkExpectation(
                    374,
                    "d06158b7b35b9f4d6857ed35b809ca33b843f2e49708343846c190ea84b4e2ad",
                ),
            "menu/v4_vanilla_toggle_on.png" to
                ArtworkExpectation(
                    387,
                    "b055108939a6b8c07c408ffa5ba53b24cf37aa15690baa938b8a8a37bb75459b",
                ),
        )

    private val PLATFORM_ARTWORK =
        linkedMapOf(
            "frames/hover.png" to
                ArtworkExpectation(
                    151,
                    "73460b5b00c8d5f984dd274c8852c44dd05f8819679691f92e624f8ada3e9a31",
                ),
            "icons/back.png" to
                ArtworkExpectation(
                    111,
                    "651f99c806c5d57f204d4505a9452d0a9e51f1e63ea85bc8fb22be6ea6805441",
                ),
            "icons/blank.png" to
                ArtworkExpectation(
                    75,
                    "a901afae7bdb66678f08a39b32f8a46da9864c8a64fabc0e77a7f12b93df12ba",
                ),
            "icons/close.png" to
                ArtworkExpectation(
                    139,
                    "7765185bdc454529602d98c0e9551c97063e6ee09ed4537fa4845103d2015313",
                ),
            "icons/next.png" to
                ArtworkExpectation(
                    118,
                    "dfa66166eefc04906f4d2d07d93a9b18249143def5d0b156c1343d1e5b151738",
                ),
            "panels/menu.png" to
                ArtworkExpectation(
                    681,
                    "9e9e6760d0ce3562000b11c6a6e9eb84d20bdd59f9d7dc9c5a72dc51c856fd64",
                ),
            "tooltips/default_bg.png" to
                ArtworkExpectation(
                    94,
                    "364059a08c651259e009cdd0aeb98f36379f6db113917a23674469ff27de3f48",
                ),
            "tooltips/default_frame.png" to
                ArtworkExpectation(
                    112,
                    "a1c5355ab5945428d821a62a0eab7948f04443c7622e1fbd96ea67776e6da966",
                ),
        )
}
