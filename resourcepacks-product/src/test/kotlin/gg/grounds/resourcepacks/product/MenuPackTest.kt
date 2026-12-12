package gg.grounds.resourcepacks.product

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class MenuPackTest {
    @Test
    fun `platform zip ships final v4 corner tiles and provenance`() {
        ProductGraph.secureReleaseInputs().use { secured ->
            val parent = java.nio.file.Files.createTempDirectory("menu-pack-v4-")
            val scratch = SecureOwnedDirectory.create(parent, ".menu-pack-")
            try {
                val built = ReleasePackComposer.build(secured.packs, scratch, PackComposerHooks())
                val zipPath =
                    scratch.stablePath.resolve(
                        built.single { it.pack.role == PackRole.PLATFORM }.scratchFile
                    )
                ZipFile(zipPath.toFile()).use { zip ->
                    listOf(
                            "assets/grounds/textures/font/menu/v4_inventory_bottom_left.png",
                            "assets/grounds/textures/font/menu/v4_inventory_bottom_right.png",
                            "assets/grounds/textures/font/menu/v4_inventory_top_left.png",
                            "assets/grounds/textures/font/menu/v4_inventory_top_right.png",
                            "assets/grounds/textures/font/menu/v4_frame_bottom_edge.png",
                            "assets/grounds/textures/font/menu/v4_frame_top_edge.png",
                            "assets/grounds/licenses/vanilla-settings-texture-provenance.json",
                        )
                        .forEach { path -> assertNotNull(zip.getEntry(path), path) }
                }
            } finally {
                scratch.close()
                parent.toFile().deleteRecursively()
            }
        }
    }

    @Test
    fun `platform zip ships menu pack entries with pinned sizes and hashes`() {
        ProductGraph.secureReleaseInputs().use { secured ->
            val parent = java.nio.file.Files.createTempDirectory("menu-pack-")
            val scratch = SecureOwnedDirectory.create(parent, ".menu-pack-")
            try {
                val built = ReleasePackComposer.build(secured.packs, scratch, PackComposerHooks())
                val zipPath =
                    scratch.stablePath.resolve(
                        built.single { it.pack.role == PackRole.PLATFORM }.scratchFile
                    )
                ZipFile(zipPath.toFile()).use { zip ->
                    MENU_EXPECTATIONS.forEach { (path, expected) ->
                        val (expectedSize, digest) = expected
                        val entry = assertNotNull(zip.getEntry(path), path)
                        assertEquals(expectedSize, entry.size, path)
                        val actual =
                            zip.getInputStream(entry).use { input ->
                                MessageDigest.getInstance("SHA-256")
                                    .digest(input.readBytes())
                                    .joinToString("") { "%02x".format(it) }
                            }
                        assertEquals(digest, actual, path)
                    }
                    assertEquals(MENU_SPRITE_PIXELS_SHA256, spritePixelSha256(zip))
                    assertNotNull(zip.getEntry("assets/minecraft/shaders/core/text.vsh"))
                }
            } finally {
                scratch.close()
                parent.toFile().deleteRecursively()
            }
        }
    }

    @Test
    fun `platform claims both gui shaders next to the text shader`() {
        val claims =
            ProductGraph.packs
                .last()
                .contributions
                .single { it.id.toString() != "grounds:dialogue" }
                .vanillaClaims
                .map { it.path.toString() }
                .toSet()

        assertEquals(
            setOf(
                "assets/minecraft/shaders/core/gui.fsh",
                "assets/minecraft/shaders/core/gui.vsh",
                "assets/minecraft/shaders/core/text.vsh",
            ),
            claims.filter { it.startsWith("assets/minecraft/shaders/") }.toSet(),
        )
    }

    private fun spritePixelSha256(zip: ZipFile): String {
        val digest = MessageDigest.getInstance("SHA-256")
        MENU_EXPECTATIONS.keys
            .filter { it.startsWith("assets/grounds/textures/font/menu/") && it.endsWith(".png") }
            .sorted()
            .forEach { path ->
                val entry = assertNotNull(zip.getEntry(path), path)
                val image =
                    zip.getInputStream(entry).use { input ->
                        checkNotNull(ImageIO.read(input)) { "Invalid PNG in platform pack: $path" }
                    }
                digest.update(path.toByteArray(Charsets.UTF_8))
                digest.update(0.toByte())
                digest.update(
                    ByteBuffer.allocate(8).putInt(image.width).putInt(image.height).array()
                )
                val row = ByteArray(image.width * 4)
                for (y in 0 until image.height) {
                    var offset = 0
                    for (x in 0 until image.width) {
                        val argb = image.getRGB(x, y)
                        row[offset++] = (argb ushr 16).toByte()
                        row[offset++] = (argb ushr 8).toByte()
                        row[offset++] = argb.toByte()
                        row[offset++] = (argb ushr 24).toByte()
                    }
                    digest.update(row)
                }
            }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        /** SHA-256 over sorted generator PNG paths, dimensions, and normalized RGBA pixels. */
        const val MENU_SPRITE_PIXELS_SHA256 =
            "ef72438e721d118747b3d24a3c2d10f8694c1c9a2bf795adfb3a22f96d840b5a"

        /** Generator output pins plus the preserved legacy sprite and product shader baselines. */
        val MENU_EXPECTATIONS: Map<String, Pair<Long, String>> =
            mapOf(
                "assets/grounds/font/menu/art.json" to
                    (247_786L to
                        "2029e2ea02a6580a888b692a1ec96f2a250250124ed0f2b0662f57d047adb7f9"),
                "assets/grounds/font/menu/space.json" to
                    (433L to "376ee38fb6e43bd2f193d221272ea5b2235018b1eff0a45c48c5db4e815d1d7a"),
                "assets/grounds/font/menu/text_0.json" to
                    (16_244L to "513a9830d3e501c2df942d6812216dbb6c98b2297f51ff84e599081e733b1e26"),
                "assets/grounds/font/menu/text_1.json" to
                    (16_243L to "fed55fd6a6c19c0327556d4923ba39bd4b604cddf060e39dad16e0a1de868cc8"),
                "assets/grounds/font/menu/text_2.json" to
                    (16_243L to "c613e2b95dadce54d5d1037f06f999819902a5eda75430a8e2842774d515744a"),
                "assets/grounds/font/menu/text_3.json" to
                    (16_243L to "16c3ca5afca1e73974a53cfbb8d9d040ebee4ce1de97b6eca18e6b83be860ba2"),
                "assets/grounds/font/menu/text_4.json" to
                    (16_243L to "bab2de90d115a12c913b84e77989ba3f0bfe1430c3f92ed8a9157fd1cee291ea"),
                "assets/grounds/font/menu/text_5.json" to
                    (16_243L to "fb047286617434ecac5fb3a54086249f615c2ffb9b26cf9daaa7fb9411af7012"),
                "assets/grounds/font/menu/text_6.json" to
                    (16_243L to "c0580a064621dd288d5fd4ed34dfa428d9038f5fa9291c47b493b7f121233bb5"),
                "assets/grounds/font/menu/text_7.json" to
                    (16_243L to "992a2c3c8aafc27c6a478df5bfd453bcfd99b4aa8d81f2567e46da0d94a6e1d6"),
                "assets/grounds/font/menu/text_8.json" to
                    (16_245L to "ef68e198654f53d962325a192e4aa4b4d3c57051e5bb60a5f7189c11a428c767"),
                "assets/grounds/font/menu/title.json" to
                    (16_247L to "a2f211b7b8224fd17a7d68dd0c2e186158f844f27bac83f1c24116a7042e20bc"),
                "assets/grounds/textures/font/menu/arrow_left.png" to
                    (128L to "197849612738a0ce2f9e96f665ac22c0a757b22678f359f948d7f9e53c068a97"),
                "assets/grounds/textures/font/menu/arrow_right.png" to
                    (131L to "e89e9396dbd5d40192dd9e385f3d30f7357cb9932d829ec53ae84ae332389415"),
                "assets/grounds/textures/font/menu/card_af.png" to
                    (243L to "7ca0969dfe73de4fe80aa7f3d59bd86566ec0f330eb51568adc2d2df0ccf831f"),
                "assets/grounds/textures/font/menu/card_as.png" to
                    (337L to "0d52a979191e3224955cafb33cc26122922d239b0fd0f2ccca14ddfa030241b9"),
                "assets/grounds/textures/font/menu/card_eu.png" to
                    (357L to "ec8e5842ca124705b37fd3058554b7a6a36d4c94247df988e8734b36c80016b2"),
                "assets/grounds/textures/font/menu/card_na.png" to
                    (302L to "5dd184f865e9c70d6bd0ea62219c40a29e1420408e6d8e989f7bdaed79dcd458"),
                "assets/grounds/textures/font/menu/card_oc.png" to
                    (298L to "850978003e42e0566872dbf6ef2f7c0999b9950c18c15a23f40eb03f3f2b6b54"),
                "assets/grounds/textures/font/menu/card_sa.png" to
                    (213L to "bc793640443b0ec55f4ab1f765e832c44119cd6035204e4c0998d0c9a4e37446"),
                "assets/grounds/textures/font/menu/divider.png" to
                    (94L to "45cb340e1b031ede8d295e4f2ce4015ef7094ac28b7ef694d36d03c244cf8876"),
                "assets/grounds/textures/font/menu/hit_1.png" to
                    (73L to "d5be3a3ebb8695ea5be637929f38f875fd07926d5b79006fa6bd9884e60c8e56"),
                "assets/grounds/textures/font/menu/hit_128.png" to
                    (106L to "1f6753c42d4032a5ddc4cbd00eabad4227eba82f25515505877dab0658591030"),
                "assets/grounds/textures/font/menu/hit_16.png" to
                    (82L to "88f145d2abf6b9397999173941f154e6b8e07df121ff0d27ef227c181a2153e9"),
                "assets/grounds/textures/font/menu/hit_2.png" to
                    (75L to "469f4de97eb8a644185fa5798cfb77fd67810f5d387c30d62abce9595f6a8333"),
                "assets/grounds/textures/font/menu/hit_256.png" to
                    (112L to "7b7e1383c5df8190b6207869dea266983ba783681ec98c82ae9263e990acb45c"),
                "assets/grounds/textures/font/menu/hit_32.png" to
                    (87L to "1955ee969239908c59c5a2d94bb882b67d31fae7f19fd1620ae3e804cbb49e62"),
                "assets/grounds/textures/font/menu/hit_4.png" to
                    (75L to "4c46856d212d19c456a007df3c5a7ff8d96c7de720ed924f33cec805db6c35bf"),
                "assets/grounds/textures/font/menu/hit_64.png" to
                    (100L to "1d68d2246495c5d023d77627960f2bf1778bc6365c089aff93cf38b8526d7b5d"),
                "assets/grounds/textures/font/menu/hit_8.png" to
                    (79L to "99d24af41f65a9b552ec106494c39d8252442eb556c7f5bbf538f7c57db9378e"),
                "assets/grounds/textures/font/menu/icon_globe.png" to
                    (205L to "b7cd1a03f046ffba54f00909c71534c533516aa9fb465babba69dc6aa89fbabd"),
                "assets/grounds/textures/font/menu/icon_hand.png" to
                    (111L to "6c62fd61bffd86905c3495904c37241b98bcc0ee36dd77c92ff7627b1e3f39ad"),
                "assets/grounds/textures/font/menu/icon_signal.png" to
                    (157L to "1eb466558c2cd2b0ee51929abd6160f0ca63f64c6b52ed633af23f0abbcef0db"),
                "assets/grounds/textures/font/menu/map2_af.png" to
                    (468L to "09ae3b8c03084041f8943c41ccd173e466bde56121291ac521e0c530344da3ef"),
                "assets/grounds/textures/font/menu/map2_as.png" to
                    (1_244L to "d48aff6683609f93b2145bde2cb2e46773d318575bb0844a8073bcf4917e4376"),
                "assets/grounds/textures/font/menu/map2_as_picked.png" to
                    (1_244L to "2115b457c9e8e3f41dff55c00b4239a0bc9fd9cb48977940ed2ddfbc9131f5e9"),
                "assets/grounds/textures/font/menu/map2_eu.png" to
                    (599L to "eceef338db9228c97f82dc0a676038915e5105deae94b8f10df09199ee778d3e"),
                "assets/grounds/textures/font/menu/map2_eu_picked.png" to
                    (599L to "208c9b87d27a4626d1fa8c5e5d202fb53a1b99feba278a062f9adf5dcb361fc5"),
                "assets/grounds/textures/font/menu/map2_na.png" to
                    (1_120L to "b197322ee1463745b5b5e55c36c68e35d4e3a0b0ec827da4dec2211d804d91e7"),
                "assets/grounds/textures/font/menu/map2_na_picked.png" to
                    (1_120L to "3eff6b9f109ee4897c238450349af2b11bc05949db4ddbf7df5ab5839be5b183"),
                "assets/grounds/textures/font/menu/map2_oc.png" to
                    (395L to "2b706d442983b972d6a9d333611edcd16f8c3574235ffc58236a15530f544d3c"),
                "assets/grounds/textures/font/menu/map2_oc_picked.png" to
                    (395L to "60e4d1cc774e656c3b9e40aae357f20215d4f66a424ba1682ac1195ab411bc67"),
                "assets/grounds/textures/font/menu/map2_sa.png" to
                    (399L to "fa11f6c37e22857e78e93773b9b349b73ea7425b569c47300381a7525b6737e2"),
                "assets/grounds/textures/font/menu/map3_af.png" to
                    (520L to "13f87ebdc4add333df7cbeab960a2626d09494ffb6274a1ab936637aaf00cbcf"),
                "assets/grounds/textures/font/menu/map3_af_picked.png" to
                    (685L to "3b3a423862206cd080de51d7d16c774530ddcff84ef980e4ef947fd8de316303"),
                "assets/grounds/textures/font/menu/map3_as.png" to
                    (1_343L to "29f0e45d7e2d8a985fddf04fe599adb14c7a634c8ec48bd6c387e0ff6e6b80f1"),
                "assets/grounds/textures/font/menu/map3_as_picked.png" to
                    (1_820L to "f927c2e44a1f9276626cbf8a5ce988527956881033a6da0498ad918a9aeb82aa"),
                "assets/grounds/textures/font/menu/map3_eu.png" to
                    (651L to "84e76f79a43b052e571fc7bb73d481516ab1bc91ccba807483fe1609e97d47c8"),
                "assets/grounds/textures/font/menu/map3_eu_picked.png" to
                    (846L to "2f87894daf284022d26505a0da7827d1270bc0e870c1cb2b5fbe36cf4a719763"),
                "assets/grounds/textures/font/menu/map3_na.png" to
                    (1_220L to "b017c1918000e3e92e4de34959634e69f99bc2ff3efdcafddd75e4cd49f31e01"),
                "assets/grounds/textures/font/menu/map3_na_picked.png" to
                    (1_627L to "95a276de1f225a15bfb976b417a8a5f59a190d8bfa3f6d0c894232d1eebfc155"),
                "assets/grounds/textures/font/menu/map3_oc.png" to
                    (429L to "630c54660975e1c1c71e9e4974a7017cc5a288eae046fd2921cd44eb64943717"),
                "assets/grounds/textures/font/menu/map3_oc_picked.png" to
                    (593L to "69862c37ce001e16be508105844eb5d320e051047962d7c313501e7f8b1ae1ac"),
                "assets/grounds/textures/font/menu/map3_sa.png" to
                    (437L to "7ea0125a44adea449f3ef461ff63a815598cde0522452cf88f58cb27e17fdb5a"),
                "assets/grounds/textures/font/menu/map3_sa_picked.png" to
                    (563L to "56da1577570d293392f7fa6f46816f0aa77988af436812d61e37f9db3e871115"),
                "assets/grounds/textures/font/menu/map_af.png" to
                    (321L to "d301eeb129615f9fb6ef3bd1be936cfa5f01a66d539a1cdc5498d41f379cd29a"),
                "assets/grounds/textures/font/menu/map_as.png" to
                    (827L to "52b8935b10cab896175dc4e9b534410be4e1e593b37db9e100224e7fc79ac18b"),
                "assets/grounds/textures/font/menu/map_as_picked.png" to
                    (827L to "00ef35622d34c5c8e1c4a283bf9b08466442d1c2ff5cb84a29cc815cc101b650"),
                "assets/grounds/textures/font/menu/map_eu.png" to
                    (365L to "b156b091199e938a8232364163c3c6c36fcffbbd488c84096c7e4e86ce55a74d"),
                "assets/grounds/textures/font/menu/map_eu_picked.png" to
                    (365L to "1568a685e3b4a02b628ce36e97bf8dc0cb0f8622b0a35bd92085dad8cb385ccd"),
                "assets/grounds/textures/font/menu/map_na.png" to
                    (670L to "bf03a0f2418b5b966d262f6897a3f792eef2f6b4d9ff6f42bd5e35ae764baf6b"),
                "assets/grounds/textures/font/menu/map_na_picked.png" to
                    (670L to "2f81d49dbd2e3dfddac83f618f68feed8860c2fcbfba6d43b5a06936923cf55b"),
                "assets/grounds/textures/font/menu/map_oc.png" to
                    (262L to "69f44ab1be75c115573a93cc26d44ae649f2d139559e457c183bb6c75030ddeb"),
                "assets/grounds/textures/font/menu/map_oc_picked.png" to
                    (262L to "05cc8de6a4392d796e58d9f9cf46f740ab521a7dc5b5c6851aba1ba55119faa2"),
                "assets/grounds/textures/font/menu/map_sa.png" to
                    (266L to "4f3b95637701e453eb2e05b334a00bfd2a1f17a131bdbeb4f5ef7f100307d8c5"),
                "assets/grounds/textures/font/menu/map_sea.png" to
                    (348L to "38fb275453a1724d315966f2963bb6beefa6e425fd5ab2d44e1d4ea268de0cd5"),
                "assets/grounds/textures/font/menu/map_sea3_l.png" to
                    (2_281L to "fe233ff66f5f3b0bf42c9019fbbf2a99b909d1d4eee4d347fed082ab79efdb50"),
                "assets/grounds/textures/font/menu/map_sea3_r.png" to
                    (2_860L to "499a29a22e97059e84f6e0489fabc779f9071e35788b6628e4f5aaebfc2a7845"),
                "assets/grounds/textures/font/menu/map_sea_l.png" to
                    (438L to "fcb9ffb65e4332d9b688f72389424738f5a95bb398445b7dc9e7fd639d0b6a53"),
                "assets/grounds/textures/font/menu/map_sea_r.png" to
                    (441L to "f9d3ad43c342e60c0b7496bfbb8ae757a41983fbcaeab1444fb38f8a4393576d"),
                "assets/grounds/textures/font/menu/map_zone.png" to
                    (81L to "1d2da3bbcfc5868db44a3b8016075fba0158c0b2fc1eb945a27bd3211171ac12"),
                "assets/grounds/textures/font/menu/nav_button.png" to
                    (133L to "5bac550c855ad2677ae9bac6f24926fa0305ec6170cbfe0852ec43918f777f42"),
                "assets/grounds/textures/font/menu/nav_panel.png" to
                    (430L to "1a233e1ec812f194a0bbe3d951697a394557d7146d81e75c3cfa60985686ca47"),
                "assets/grounds/textures/font/menu/nav_panel_2.png" to
                    (502L to "eb6c40c763b40c424fb382a13b88b97d630d77d2188de271f4cae36a212872ab"),
                "assets/grounds/textures/font/menu/nav_panel_3.png" to
                    (514L to "4981898f5704406e607dc6a0571a282bd9b4db7e17aecd127df94994519bd212"),
                "assets/grounds/textures/font/menu/nav_selected.png" to
                    (139L to "caa178905b842d568fc0a9b3d38918b3fe7a0ff40d28f9c637b845cc7c002b7d"),
                "assets/grounds/textures/font/menu/panel.png" to
                    (407L to "0cd2c7f7a70a53701b6ce5e75ec6efe8fed7209701a5ffecd0a4363ba9f545db"),
                "assets/grounds/textures/font/menu/pill_1.png" to
                    (78L to "9e7cf515077d8847d485236cdd76d988625e74da8ddcbba550ecee5fefc56385"),
                "assets/grounds/textures/font/menu/pill_128.png" to
                    (122L to "b666e26fa1b77e86debda3a01c7c260def8a0e96b883aea64b60e96fa638912c"),
                "assets/grounds/textures/font/menu/pill_16.png" to
                    (90L to "51c1a79c13d1ce9c1282bf206515042bb3c471b195d8c10889430bca093ce164"),
                "assets/grounds/textures/font/menu/pill_2.png" to
                    (82L to "769d4f55ecd3d727caa57581648aaba0f388ece3eba7ee80a818e06dda4a8d07"),
                "assets/grounds/textures/font/menu/pill_32.png" to
                    (94L to "711db4d2b1803ecfc0d7898bf4afdbffb761f6d9fa3cc58d6617ab427862a765"),
                "assets/grounds/textures/font/menu/pill_4.png" to
                    (83L to "775b2ddb642312a3900cd9fa58a8a80c639006f4b5297e2cc5f141158d0e03a8"),
                "assets/grounds/textures/font/menu/pill_64.png" to
                    (113L to "2f28036b823590780689ee8e49562ab01f4d2d33691c3d2cc3b8c3bf8a4b494b"),
                "assets/grounds/textures/font/menu/pill_8.png" to
                    (87L to "1f318131d3147c4b72e32dad477582561a3927c129d8b86d056a60ea79271c97"),
                "assets/grounds/textures/font/menu/pill_l.png" to
                    (83L to "b225fc1a1c44bf1d2687c7a954fad81a9dd9107aff3c5a6e0851adcc970a1593"),
                "assets/grounds/textures/font/menu/pill_r.png" to
                    (83L to "2c73d3a21794734158c4ff5bf7d53cf7230102e6de115f044fea3b53295e08d6"),
                "assets/grounds/textures/font/menu/region_panel.png" to
                    (588L to "8e5825f5b397b92f7eaa1099104158d4b15bef043c32420a550b8a4728011675"),
                "assets/grounds/textures/font/menu/region_panel_l.png" to
                    (606L to "f5dc182d9d049992c5a87401dac73a4078f8dd3d9f09d6ec4f7349bb24052121"),
                "assets/grounds/textures/font/menu/region_panel_r.png" to
                    (608L to "2b71987127d825fc8a0fec62ff993a057c2b6ee429a3a9bd9c8fb2fa506b8673"),
                "assets/grounds/textures/font/menu/row.png" to
                    (147L to "e25804d9002924bd2bd1cdfdbb09993c098cfb769540af4bce5aab1effdabdd9"),
                "assets/grounds/textures/font/menu/row_tall_l.png" to
                    (162L to "7d779a3459663c93cf93f2af83fcec6eb094dc3e31d10b261e18fbcbcc924bc4"),
                "assets/grounds/textures/font/menu/row_tall_r.png" to
                    (165L to "8d359d9787a583b1e732a6e5296c264d439eec38f74ad9d037135eec1f102a70"),
                "assets/grounds/textures/font/menu/row_wide_l.png" to
                    (138L to "bb98a7bbd49a9fbbfba0cef18e13fff08fa61799eb500e460d6f8a8e72ef7c5a"),
                "assets/grounds/textures/font/menu/row_wide_r.png" to
                    (141L to "78dd9707f4a9a3bcfb7815bdff4bd7484f12dee1ba63e2bd65c6eb6269db123f"),
                "assets/grounds/textures/font/menu/settings_panel.png" to
                    (562L to "98e0568c2203b21a9e86cda8085b2c3be6767378a369d35b8a60aee1898ba983"),
                "assets/grounds/textures/font/menu/settings_panel_2.png" to
                    (640L to "a626782a8f6e625d965224505dbe893016609261cab62d7f84c776c381efc126"),
                "assets/grounds/textures/font/menu/tabs_content_3_l.png" to
                    (622L to "b2c7c94cca510d184ef7488b1411a2e1bff1935e2134c17bfea04ec36ea42f7c"),
                "assets/grounds/textures/font/menu/tabs_content_3_r.png" to
                    (624L to "9c07bf8537e3a4db84a765aaaee231c9554e1a8218b198e713f6d9611496c897"),
                "assets/grounds/textures/font/menu/tabs_content_panel.png" to
                    (562L to "98e0568c2203b21a9e86cda8085b2c3be6767378a369d35b8a60aee1898ba983"),
                "assets/grounds/textures/font/menu/toggle_off.png" to
                    (126L to "ede564a42b07d0670bdc3a29086cce9a436098cb0df39729c4c1163e292f5fab"),
                "assets/grounds/textures/font/menu/toggle_on.png" to
                    (129L to "00874ff90dd9484221fdf5fc739d50d76a6b7cb8eb075637d3ae644cdea0006c"),
                "assets/grounds/textures/font/menu/v4_card.png" to
                    (80L to "61120ca7972bbc699bcfc6fd164b59fbf1ce11fdbb72030136b822d515bb9ca0"),
                "assets/grounds/textures/font/menu/v4_card_edge.png" to
                    (73L to "7b6f2e34f4fbe9a73bfac2a87cc3545cf20a07af1c3f263cc3377d50b69309bc"),
                "assets/grounds/textures/font/menu/v4_card_tall.png" to
                    (86L to "667dcb5cc6c3fe5f20ff5a0a31a3d2bb7cb08aa782c36d55da6d3574c86dcde2"),
                "assets/grounds/textures/font/menu/v4_card_tall_edge.png" to
                    (73L to "500712b751e3afe966d7fcdae64dc0e73c472672c2e41b717ce8752ce77b41b6"),
                "assets/grounds/textures/font/menu/v4_close.png" to
                    (159L to "d4a26b4644b5961cd7d3bfd260276b46e0612bf5f00136f3454f28906ee83881"),
                "assets/grounds/textures/font/menu/v4_compact_card.png" to
                    (88L to "f0e76ac9bac0481a5645ee2b778d73d2e3702d9ae47a3fac4dcc53482a0b5d31"),
                "assets/grounds/textures/font/menu/v4_compact_card_edge.png" to
                    (74L to "387b42214b244444c4528015d61ce2c3e046a12b8777811faf0f079791b73a39"),
                "assets/grounds/textures/font/menu/v4_compact_card_long.png" to
                    (92L to "536358887abd81fa8160fbf995637c225dc5b1b8943eb9f6dce70ca1428f9d6d"),
                "assets/grounds/textures/font/menu/v4_compact_card_long_edge.png" to
                    (74L to "40e722674961ea83897f8d66a0b6bbf21f3ca90ad7cf7ba173505231c629e14a"),
                "assets/grounds/textures/font/menu/v4_compact_frame_bottom.png" to
                    (93L to "4c267edabddafdd43dc387fcc2298151cc5312bc481c08c4e1d413a3dadc4203"),
                "assets/grounds/textures/font/menu/v4_compact_frame_fill.png" to
                    (88L to "f0e76ac9bac0481a5645ee2b778d73d2e3702d9ae47a3fac4dcc53482a0b5d31"),
                "assets/grounds/textures/font/menu/v4_compact_frame_fill_edge.png" to
                    (74L to "387b42214b244444c4528015d61ce2c3e046a12b8777811faf0f079791b73a39"),
                "assets/grounds/textures/font/menu/v4_compact_frame_left.png" to
                    (75L to "8be38ce972f6d72196c34584f6b8cac7deb28c39a2b9045ca14c093f92fe3ef2"),
                "assets/grounds/textures/font/menu/v4_compact_frame_right.png" to
                    (79L to "bbc7af59723d865c7086fdfe6fa8192971c9906ae64cd19bf0a89088855f5ecc"),
                "assets/grounds/textures/font/menu/v4_compact_frame_top.png" to
                    (86L to "1af701eb1d18f8b98871b6e3eec14a2ceb197de3b83877c0b165aa38694a0b4c"),
                "assets/grounds/textures/font/menu/v4_compact_language.png" to
                    (138L to "9e55b38bf3f44e11e01a26225a46bd0b26d5c402878591dd77b4d4555c95dc54"),
                "assets/grounds/textures/font/menu/v4_compact_tab.png" to
                    (129L to "fb7b490ae8f0ed4f408be7e0a8a98188493ceebb7e097f4ac55656e23aa46662"),
                "assets/grounds/textures/font/menu/v4_compact_tab_selected.png" to
                    (132L to "aa85c7dbc193c5ee094ff754e7a4e1a8af916416759214e31f0b977ca633f725"),
                "assets/grounds/textures/font/menu/v4_dim.png" to
                    (95L to "ecb29685fafc60c9143b569239984b389b32c1af1425856c8065d1770d056694"),
                "assets/grounds/textures/font/menu/v4_dim_edge.png" to
                    (73L to "bacdb87530186d004ec4fa6ce712d221c24d53124755626dad9eb04faaa7d93e"),
                "assets/grounds/textures/font/menu/v4_frame_bottom.png" to
                    (93L to "4c267edabddafdd43dc387fcc2298151cc5312bc481c08c4e1d413a3dadc4203"),
                "assets/grounds/textures/font/menu/v4_frame_bottom_edge.png" to
                    (80L to "fb5de049368414d36bd6961b0438d6cbfe175cca2806b9aa8d7f944aef126539"),
                "assets/grounds/textures/font/menu/v4_frame_fill.png" to
                    (80L to "61120ca7972bbc699bcfc6fd164b59fbf1ce11fdbb72030136b822d515bb9ca0"),
                "assets/grounds/textures/font/menu/v4_frame_fill_edge.png" to
                    (73L to "7b6f2e34f4fbe9a73bfac2a87cc3545cf20a07af1c3f263cc3377d50b69309bc"),
                "assets/grounds/textures/font/menu/v4_frame_fill_tall.png" to
                    (86L to "667dcb5cc6c3fe5f20ff5a0a31a3d2bb7cb08aa782c36d55da6d3574c86dcde2"),
                "assets/grounds/textures/font/menu/v4_frame_fill_tall_edge.png" to
                    (73L to "500712b751e3afe966d7fcdae64dc0e73c472672c2e41b717ce8752ce77b41b6"),
                "assets/grounds/textures/font/menu/v4_frame_left.png" to
                    (75L to "8be38ce972f6d72196c34584f6b8cac7deb28c39a2b9045ca14c093f92fe3ef2"),
                "assets/grounds/textures/font/menu/v4_frame_right.png" to
                    (79L to "bbc7af59723d865c7086fdfe6fa8192971c9906ae64cd19bf0a89088855f5ecc"),
                "assets/grounds/textures/font/menu/v4_frame_top.png" to
                    (86L to "1af701eb1d18f8b98871b6e3eec14a2ceb197de3b83877c0b165aa38694a0b4c"),
                "assets/grounds/textures/font/menu/v4_frame_top_edge.png" to
                    (80L to "25719dcee3294ff6eb17da2f99c8291ec8b098d2e243a8aefef0c641d7f670ac"),
                "assets/grounds/textures/font/menu/v4_header.png" to
                    (80L to "aaf1e10ab638fe663aa62b08282c9a71ed46b9d5e34cb26fe72225c59f9c778c"),
                "assets/grounds/textures/font/menu/v4_header_edge.png" to
                    (73L to "43e9ff3466ffa4f5c599e9473d9c460845e25d3c8f9d985de8ed369bd67cb707"),
                "assets/grounds/textures/font/menu/v4_header_tall.png" to
                    (85L to "30c12cc0748cc23180b6568e01a06de97b706bda55c844bb194c6c176189e8b3"),
                "assets/grounds/textures/font/menu/v4_header_tall_edge.png" to
                    (73L to "1d0c7f6c1fd03bac9dcf8fbb0060e816c59514e00c269766ff410bc8313f2751"),
                "assets/grounds/textures/font/menu/v4_icon_alerts.png" to
                    (222L to "d88320d109e733beea1c16d9a358bce5ead6fdd773eb5929bfbd67ebde22ace4"),
                "assets/grounds/textures/font/menu/v4_icon_auto_requeue.png" to
                    (207L to "b372eabb6f38565415e00d46e8687c7d1bff9ae92ea835d7f03403120731718c"),
                "assets/grounds/textures/font/menu/v4_icon_chat.png" to
                    (154L to "2636b1a1ec7c478c8054da8fea78c6ac60b4842428ae32bbfe44f0106e201e2a"),
                "assets/grounds/textures/font/menu/v4_icon_chat_filter.png" to
                    (206L to "5f69ae689c92e8af8adbb46cad966dc165c0248b1c2848a11199dd3bdb23b2df"),
                "assets/grounds/textures/font/menu/v4_icon_friend_alerts.png" to
                    (222L to "d88320d109e733beea1c16d9a358bce5ead6fdd773eb5929bfbd67ebde22ace4"),
                "assets/grounds/textures/font/menu/v4_icon_friend_requests.png" to
                    (485L to "46e5d4d6cc55326e43b3804cff94871a783f6162a89b2f7eb5b90a2d51073224"),
                "assets/grounds/textures/font/menu/v4_icon_gameplay.png" to
                    (210L to "47314b301d2897315ac0696728d793abbb585617b35e42b7786ffd1183681811"),
                "assets/grounds/textures/font/menu/v4_icon_general.png" to
                    (221L to "b00e229090b256281c8ffa6a5e4cc659ebe264cb5526820a3bf105d288fe1062"),
                "assets/grounds/textures/font/menu/v4_icon_global_chat.png" to
                    (154L to "2636b1a1ec7c478c8054da8fea78c6ac60b4842428ae32bbfe44f0106e201e2a"),
                "assets/grounds/textures/font/menu/v4_icon_language.png" to
                    (237L to "9d43723fa589549b9c2517bdaf81ac793f62406e5ba4d64916ecf3a120f8d12a"),
                "assets/grounds/textures/font/menu/v4_icon_match_sound.png" to
                    (162L to "a21ab9c98640ae79febe06a7f546ab7bb4e2cc46e3dd034d6910cc76a6cc1463"),
                "assets/grounds/textures/font/menu/v4_icon_mention_sound.png" to
                    (231L to "783846380f7cd954e0ad73832eb96e339e480eb85d15a7a19063e03787615e2e"),
                "assets/grounds/textures/font/menu/v4_icon_particles.png" to
                    (208L to "0a03f66667212f65108ab68446fa005f2427fe66a3b69e584b7b4bbd45fc3c25"),
                "assets/grounds/textures/font/menu/v4_icon_party_invites.png" to
                    (169L to "ada75e5483497e781a3d01bc7275409fc4f9527618393fc2a26bb93532ad674f"),
                "assets/grounds/textures/font/menu/v4_icon_party_voice.png" to
                    (222L to "32f2f0f5fa366d66b5d071d8c369a855c99668d047ae6ceddf674cc6ed6a6af6"),
                "assets/grounds/textures/font/menu/v4_icon_private_messages.png" to
                    (154L to "2636b1a1ec7c478c8054da8fea78c6ac60b4842428ae32bbfe44f0106e201e2a"),
                "assets/grounds/textures/font/menu/v4_icon_region.png" to
                    (218L to "669fa35facfbb928829df45cc25d0d5300b56f4b009ba9d975514db4fe83ae28"),
                "assets/grounds/textures/font/menu/v4_icon_region_preference.png" to
                    (218L to "669fa35facfbb928829df45cc25d0d5300b56f4b009ba9d975514db4fe83ae28"),
                "assets/grounds/textures/font/menu/v4_icon_sidebar.png" to
                    (160L to "a4b87647743fcec1a97d4c477f513b98e4685083bd7789ee5f2a7fdd83db2839"),
                "assets/grounds/textures/font/menu/v4_icon_social.png" to
                    (485L to "46e5d4d6cc55326e43b3804cff94871a783f6162a89b2f7eb5b90a2d51073224"),
                "assets/grounds/textures/font/menu/v4_icon_voice.png" to
                    (162L to "a21ab9c98640ae79febe06a7f546ab7bb4e2cc46e3dd034d6910cc76a6cc1463"),
                "assets/grounds/textures/font/menu/v4_icon_voice_hints.png" to
                    (162L to "a21ab9c98640ae79febe06a7f546ab7bb4e2cc46e3dd034d6910cc76a6cc1463"),
                "assets/grounds/textures/font/menu/v4_inventory_bottom_left.png" to
                    (101L to "941a1a1416ae0851e78ea1f6110038cea0eef71ba457e86b9b2e83482294826b"),
                "assets/grounds/textures/font/menu/v4_inventory_bottom_right.png" to
                    (105L to "f8997f3e586d0d0dc143c2f3e320643b03954292f5ce1b3d891fd0e516786efe"),
                "assets/grounds/textures/font/menu/v4_inventory_top_left.png" to
                    (93L to "f53befb243b7e79271db0daf530350cbc122406e8ded959bcc0af9a6b25bb9de"),
                "assets/grounds/textures/font/menu/v4_inventory_top_right.png" to
                    (102L to "502d8ca507e982aa625657cc8a2ec0a48c8dbbcbda8bab415eabbfb90074216e"),
                "assets/grounds/textures/font/menu/v4_language_chevron.png" to
                    (83L to "ba50b2df56c6b97e006d397a69730f3cab3352fa372b2cd1e24a477967009840"),
                "assets/grounds/textures/font/menu/v4_language_option.png" to
                    (138L to "9e55b38bf3f44e11e01a26225a46bd0b26d5c402878591dd77b4d4555c95dc54"),
                "assets/grounds/textures/font/menu/v4_language_selected.png" to
                    (216L to "021122f61c6c0bfd2acd723ab3132ae9e264f60daf2e1ad2b5686f923d4bc54b"),
                "assets/grounds/textures/font/menu/v4_language_wide.png" to
                    (145L to "f2dd69268432fc8f1a3648ffe99099d4a8742905fa8fc86605eeeee788308e1f"),
                "assets/grounds/textures/font/menu/v4_language_wide_selected.png" to
                    (225L to "e96086f3c1721fc140f4903b359c58c60dba57506479a9b268caa51387aae824"),
                "assets/grounds/textures/font/menu/v4_map_backdrop.png" to
                    (110L to "746324d50f5fc0296d1541928a63a9fceccb67d2d5f8f621493a2e8c382950dc"),
                "assets/grounds/textures/font/menu/v4_map_backdrop_edge.png" to
                    (77L to "f7a03a8a40a6a0c4cffea0d70338eaa0f84bf2fa319fae56cce79ebbcb7d2369"),
                "assets/grounds/textures/font/menu/v4_mode_automatic.png" to
                    (159L to "16660b61694493262ecdbd5e475bd8f6532611295330aecb282eedbaaa0f1fe9"),
                "assets/grounds/textures/font/menu/v4_mode_check.png" to
                    (113L to "9e4860d45bdbad06a0113da2da9de06381bb330adab46c84d8459d0b47c08e0e"),
                "assets/grounds/textures/font/menu/v4_mode_manual.png" to
                    (159L to "834a453f615ecf0a9f0baba55d26615d51b930a59977f8569f2018a1b02944ba"),
                "assets/grounds/textures/font/menu/v4_tab.png" to
                    (129L to "fb7b490ae8f0ed4f408be7e0a8a98188493ceebb7e097f4ac55656e23aa46662"),
                "assets/grounds/textures/font/menu/v4_tab_selected.png" to
                    (132L to "aa85c7dbc193c5ee094ff754e7a4e1a8af916416759214e31f0b977ca633f725"),
                "assets/grounds/textures/font/menu/v4_vanilla_toggle_off.png" to
                    (374L to "d06158b7b35b9f4d6857ed35b809ca33b843f2e49708343846c190ea84b4e2ad"),
                "assets/grounds/textures/font/menu/v4_vanilla_toggle_on.png" to
                    (387L to "b055108939a6b8c07c408ffa5ba53b24cf37aa15690baa938b8a8a37bb75459b"),
                "assets/minecraft/shaders/core/gui.fsh" to
                    (2_764L to "1506b3752a3cfb99e02cf3c6c5e349d5dca70e09d2ea97fe8db1eca3f201522f"),
                "assets/minecraft/shaders/core/gui.vsh" to
                    (3_927L to "be1cacd587abd7e2bb3dccefc9fbdb484cc83300079958bffbd0215bd05086c8"),
                "assets/grounds/licenses/vanilla-settings-texture-provenance.json" to
                    (5_253L to "50c60d0fb3907568a0bb26014c92eb5e239e024a1f4ea56aabd933aa19e4459d"),
            )
    }
}
