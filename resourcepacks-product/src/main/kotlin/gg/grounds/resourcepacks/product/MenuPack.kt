package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.PackEntry
import gg.grounds.resourcepack.api.PackPath
import gg.grounds.resourcepack.api.VanillaPathClaim
import java.security.MessageDigest

/**
 * Fonts and `gui` shaders for the plugin-player dialog-body settings menu.
 *
 * Font metadata and provenance are copied from plugin-player's `common/build/menu-pack/` output and
 * pinned by size and SHA-256. The GUI shaders retain their product-owned baseline bytes. Sprite
 * PNGs are platform artwork under `art/platform/menu/` and are pinned in [ProductGraph].
 */
internal object MenuPack {
    private const val RESOURCE_ROOT = "menu-pack/"

    /**
     * Vanilla `gui` core shaders that discard the 1px white focus outline a dialog body draws
     * through the custom-drawn menus. They are vanilla overrides, so they are claimed explicitly.
     */
    val vanillaClaims: Set<VanillaPathClaim> =
        setOf("assets/minecraft/shaders/core/gui.fsh", "assets/minecraft/shaders/core/gui.vsh")
            .map { VanillaPathClaim(PackPath.of(it)) }
            .toSet()

    fun entries(): List<PackEntry> =
        FILES.map { (path, expected) ->
            val bytes =
                MenuPack::class.java.getResourceAsStream(RESOURCE_ROOT + path)?.use {
                    it.readAllBytes()
                } ?: throw java.io.IOException("Missing menu pack resource: $path")
            val sha256 =
                MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
                    "%02x".format(it)
                }
            if (bytes.size.toLong() != expected.first || sha256 != expected.second) {
                throw java.io.IOException("Menu pack resource hash mismatch: $path")
            }
            PackEntry.bytes(path, bytes)
        }

    private val FILES: Map<String, Pair<Long, String>> =
        linkedMapOf(
            "assets/grounds/font/menu/compass.json" to
                (17522L to "eb9afef7b6d020bbea768b3dbdb6bddee93db2b8dd331febb960854788fb44e7"),
            "assets/grounds/font/menu/compass_title.json" to
                (1421L to "3fcb07c3282fa1a5378fc6396669185668c766722009ef760183e373c5174886"),
            "assets/grounds/font/menu/selector.json" to
                (4816L to "fb9aa893f672b9396a1961405f3b1c24fdeb5b5186d6193a115227cb111f3053"),
            "assets/grounds/font/menu/current_art.json" to
                (53651L to "9120263b24159c3295bf19f2c87932cc5fea6d8c090ece2d96d58a95842d963d"),
            "assets/grounds/font/menu/modal_base_art_49.json" to
                (254L to "520510a945509fc430770ef36508abcec50db4fb6cf1e733276adf73a45c4486"),
            "assets/grounds/font/menu/modal_base_art_53.json" to
                (724L to "228e319a4a61913a1d27b6f34bfc70c23bdae0b33edbfde58fe589a1223f60da"),
            "assets/grounds/font/menu/modal_current_art_120.json" to
                (131L to "9f847418073a2aa41cc965c23439daa90febe71a2604796fdbe9c181456f9367"),
            "assets/grounds/font/menu/modal_current_art_53.json" to
                (688L to "f1dedcad8ce8c31acbaeb1434781e248325add61f27d4470d89601390d77d295"),
            "assets/grounds/font/menu/art.json" to
                (579_607L to "1dc2899ea9399dd5c9d6237b9b2086102671bf4cee784eb4ac519188400d66a9"),
            "assets/grounds/font/menu/concept_header_0.json" to
                (16_247L to "6ec62af7800a4beabd9a5f4725a121ad46be61e089c1cb42bc8551eaef223d07"),
            "assets/grounds/font/menu/concept_header_1.json" to
                (16_247L to "c0c6fabccbe959cfd998e867d3c1599b36619474c22e56bf25cfe55c7dbc7d0b"),
            "assets/grounds/font/menu/concept_header_2.json" to
                (16_246L to "f7a453c7c1474d31b87679f8a8ac86d2092724d339489cd9f8480e18c5e9d6a0"),
            "assets/grounds/font/menu/concept_header_3.json" to
                (16_246L to "2a2f0f1d3d21ab7eafd630b76d9613df3df9431ed7ba544ce18643c970896755"),
            "assets/grounds/font/menu/concept_header_4.json" to
                (16_246L to "2c224166b00c2832b29c099e0d3d4b5d45b3ff5548c2e3479cdbada52a68b1ac"),
            "assets/grounds/font/menu/concept_header_5.json" to
                (16_246L to "936955f0756b7296754eaf69dff6e7c0720a87c1ef9fc2b68fa3f05d7b6239ad"),
            "assets/grounds/font/menu/concept_header_6.json" to
                (16_246L to "748e3bb4c02505c7a1d34b81f060c9d39d1574929e5ea2abcecc3e8b8bc731a4"),
            "assets/grounds/font/menu/concept_header_7.json" to
                (16_246L to "186774ae1e24da67e2b46a11a8317087049fe8f2bce31f04498ea592b4c4a577"),
            "assets/grounds/font/menu/concept_header_8.json" to
                (16_248L to "dd91543bc0dafc8e077b04e9483158b1bd7d68e0a90e24a533e735e1a53ed39f"),
            "assets/grounds/font/menu/concept_hint_0.json" to
                (16_245L to "ea03b1d96c6c1a0917b10ac6253e9553a437cc2f863a59f2141513085884843d"),
            "assets/grounds/font/menu/concept_hint_1.json" to
                (16_244L to "adedc10605b81eb6689f0ceb81fecba6eb671c2cd2bc738b67f708d1a7260734"),
            "assets/grounds/font/menu/concept_hint_2.json" to
                (16_244L to "4ea515b9f666c9786c1dc2eee5ea938c9d83a67603c84a095d288cf63314ff9d"),
            "assets/grounds/font/menu/concept_hint_3.json" to
                (16_244L to "9a55150ee67e058de33802c77a107cc2271b64510d596218c9cc99f1cb511383"),
            "assets/grounds/font/menu/concept_hint_4.json" to
                (16_244L to "aba26392add1661200395bca58d6a3daca268d9c038081ed6c371fb54c6756b5"),
            "assets/grounds/font/menu/concept_hint_5.json" to
                (16_244L to "819901657b2c6221dfc9e7ad38ae03888573b25bd0bf2f7124e64460f9aea48c"),
            "assets/grounds/font/menu/concept_hint_6.json" to
                (16_244L to "f71470816001896abb16a814312fea0a197e3d5cb8a8219e7079acdb60c74b84"),
            "assets/grounds/font/menu/concept_hint_7.json" to
                (16_244L to "b838579d3041526243f6763b5b5be5b9fa7851e48be2aa293dbc1499112de833"),
            "assets/grounds/font/menu/concept_hint_8.json" to
                (16_246L to "bbdbcfb20e60f515c90b00b5011daf71d7b1ac8e4f581afdb23087fe474910c6"),
            "assets/grounds/font/menu/concept_label_0.json" to
                (16_245L to "dde525a286817b1b5f09cda5ee4eb000ea68d548e66710b342d9272c27a3260a"),
            "assets/grounds/font/menu/concept_label_1.json" to
                (16_244L to "bd39274bff0bdc79a7effe0a06d7dd26d4b6a7c0363779b61536fd1c316119c3"),
            "assets/grounds/font/menu/concept_label_2.json" to
                (16_244L to "416e8c764381e7829dfb339d816d03cbb647a63480e67aa6908a20459316fa2e"),
            "assets/grounds/font/menu/concept_label_3.json" to
                (16_244L to "b7fde762a70c43716833421fe60cc9584aa928d56fc79ac3938c547454bd8dad"),
            "assets/grounds/font/menu/concept_label_4.json" to
                (16_244L to "50dd6e5d5ad1776e6d64d3370165f94b844d86d55325b133984df70ceb9f7e3e"),
            "assets/grounds/font/menu/concept_label_5.json" to
                (16_244L to "973bf7df1c8a8dc28a5ccb92d4c654fa9e43f19d59092527309bc4f9c3c7b9ff"),
            "assets/grounds/font/menu/concept_label_6.json" to
                (16_244L to "ce8b99068c204d6c10f2f2f50d597685e78c80be39ad9fb4b77f2272035ae266"),
            "assets/grounds/font/menu/concept_label_7.json" to
                (16_244L to "3f5eea7f3c051d876d07ce7847aafa79fa590066e23cdae8b334d88877700945"),
            "assets/grounds/font/menu/concept_label_8.json" to
                (16_246L to "bb35f61dc007ca00a25daeadd06d20d2c09c51296f090af377176ff2ac9324ca"),
            "assets/grounds/font/menu/concept_section_0.json" to
                (16_247L to "8b1277d34128501dbb8ddc172549381db1450d12c4cdf4687c4d71a3730807af"),
            "assets/grounds/font/menu/concept_section_1.json" to
                (16_247L to "95ef893f9dd835ef004ce6976cb73b0a43e2bd7f89e96c051995847f71107a8d"),
            "assets/grounds/font/menu/concept_section_2.json" to
                (16_246L to "8702412dbbb2ea9cd348156ea9662ee46edca518251475dca01972b3db62b9f3"),
            "assets/grounds/font/menu/concept_section_3.json" to
                (16_246L to "d4a7236d3cb44a6aa68bb2ba4f4883591d57047ef889b3492dfe09fff902d024"),
            "assets/grounds/font/menu/concept_section_4.json" to
                (16_246L to "a3223bd38fb00ef0b27320f08110adea913f9e00dca8c1e3450996c7161f6006"),
            "assets/grounds/font/menu/concept_section_5.json" to
                (16_246L to "671715400d8a5404d4139d7fa2e8c79c6108cd7745166ff509511d68cab5ad6d"),
            "assets/grounds/font/menu/concept_section_6.json" to
                (16_246L to "ee5bc5dd92a7e36226aaea3c8ef3d12a8f83be5db7e202698c2c8095eb78bb6c"),
            "assets/grounds/font/menu/concept_section_7.json" to
                (16_246L to "3c1b957190c18a4c0d65673bc5876c6e677919323c002bf162c418570d7bb512"),
            "assets/grounds/font/menu/concept_section_8.json" to
                (16_248L to "980fd15986bd7e945fcc775edb3fd3880f2345c061047f616ee7b370beb5db4a"),
            "assets/grounds/font/menu/modal_base_art_0.json" to
                (443L to "0456c10fe8b563dee0bbc376b546b34e585d8335346be9b8116ba346088d6e01"),
            "assets/grounds/font/menu/modal_base_art_10.json" to
                (122L to "156111cf7847b501176580f94b4999690b9b41e5e8128f3c45566ac41722da09"),
            "assets/grounds/font/menu/modal_base_art_108.json" to
                (572L to "70d045ed4724b1db8e593bafec8d27c4ae22b50da4d9abcb12dd4d52ac6a5216"),
            "assets/grounds/font/menu/modal_base_art_117.json" to
                (349L to "d81eb747c0152bea6987f682c9cd0329a652eaef8d074b2f880be0cf0b5cac36"),
            "assets/grounds/font/menu/modal_base_art_120.json" to
                (131L to "cd6494484bd234e87c5a57672f456c9f360913c9632168467f87e5eeeb2abb08"),
            "assets/grounds/font/menu/modal_base_art_123.json" to
                (363L to "a27b06eedfaed379b21e916cab85624e6a2aca7a3926d3a154ffef1c7f0b584b"),
            "assets/grounds/font/menu/modal_base_art_126.json" to
                (349L to "7645aa9f52674a41e8738d1646d7b03af7bb2fdfd390661af6374cb58f92d317"),
            "assets/grounds/font/menu/modal_base_art_128.json" to
                (125L to "3f0ab6e526fc28ad23b049b0af5438ecbfcefc40f77a73232f23b09dfb72f3bb"),
            "assets/grounds/font/menu/modal_base_art_135.json" to
                (349L to "d7da495549d35c7d8ab426def713681513ebf2e1b0cfd9998adea2e3e7b37deb"),
            "assets/grounds/font/menu/modal_base_art_144.json" to
                (349L to "7e80d6b51cbe4bd5723ba118f3f1666d85af8bd3e4491735d92c619167b700fd"),
            "assets/grounds/font/menu/modal_base_art_153.json" to
                (349L to "adf8d82958a0aa61fd266d85743e2519eaaa82a1106248780f89a12745b0aa8b"),
            "assets/grounds/font/menu/modal_base_art_162.json" to
                (471L to "91d6072ce929a566bd74fddadbc4b0365b3312927997cf93fa6b5009463d9c99"),
            "assets/grounds/font/menu/modal_base_art_18.json" to
                (238L to "bd9cd68d6028e29b3ed2c59d76b2ec18795a5184780c535b9581e7623a359d6c"),
            "assets/grounds/font/menu/modal_base_art_27.json" to
                (238L to "8d63b212a759cd38122688e93d6fe00f4779dfd3a81388e5902e2de726d4f16a"),
            "assets/grounds/font/menu/modal_base_art_36.json" to
                (467L to "47e52ac465c578ac9dfd18db8190aa787bd3c3c6ebb59656038c66b20fe71dc0"),
            "assets/grounds/font/menu/modal_base_art_45.json" to
                (238L to "85fec424fdf21ba32d90f5e887ae973e5eca74d4fb3b7c0f1f6444a04b029134"),
            "assets/grounds/font/menu/modal_base_art_47.json" to
                (254L to "14d36d6878ae2b231acd7b24daa4fc78b50898ff1185a605a3b4b82b1c00fd9a"),
            "assets/grounds/font/menu/modal_base_art_51.json" to
                (694L to "387046008ec3d46ec0580c9bd14fbe8417e5ab114e88f192056f994d6c7e0b92"),
            "assets/grounds/font/menu/modal_base_art_54.json" to
                (238L to "eeb320e134a1fdae88245726f5637afcc43f5de135cf7fa8079bd3b725b6659f"),
            "assets/grounds/font/menu/modal_base_art_63.json" to
                (238L to "bee2f57b1ee922680a8b738dedfd264dc767c5a86c5b8f14fe690f260b956fde"),
            "assets/grounds/font/menu/modal_base_art_72.json" to
                (238L to "76d32162089fb48bab0099d0db04c949d2c2438f8d872f869a831d23ea072afa"),
            "assets/grounds/font/menu/modal_base_art_81.json" to
                (238L to "1f7bb30c4c302f0f346c1c90891e0683a9031195a291645e34a88780eda4cd92"),
            "assets/grounds/font/menu/modal_base_art_9.json" to
                (457L to "e788d4a39a89380f60dd2e3d6127048b97708f8c0d7ddf331f478a8d023fbdf4"),
            "assets/grounds/font/menu/modal_base_art_90.json" to
                (238L to "f55e40115048cad63d0a331d0d3e7ffdc175929c4c1b14f3460b56cfe0472b99"),
            "assets/grounds/font/menu/modal_base_art_99.json" to
                (238L to "7c014c5281b505a566f43fa7376d2863acc2998a114c279920bbb049f5178fa4"),
            "assets/grounds/font/menu/modal_base_header_13.json" to
                (16_249L to "92da88509be0f1049a8c82fc98fb36bc1793891e9626b131913540af953fc86d"),
            "assets/grounds/font/menu/modal_base_hint_129.json" to
                (16_253L to "d3580d3a3c6b5d4c83031f62f45b71946eea1697c9ffa538c01fd201bebe02c1"),
            "assets/grounds/font/menu/modal_base_hint_130.json" to
                (16_253L to "8b389879c9b21de23cb2facfafd1825bb464eb1a587c84f44fa08f4cf6bc348e"),
            "assets/grounds/font/menu/modal_base_hint_133.json" to
                (16_253L to "2527629c2b3c2f08c19ab00c4c7b3c2da992fbe0f327ccf964d1db222e0ae86a"),
            "assets/grounds/font/menu/modal_base_hint_134.json" to
                (16_253L to "7db84af6a4e39fe6725d4172c0319b73c4c47e40f73b24bd17c09f428025e82e"),
            "assets/grounds/font/menu/modal_base_hint_135.json" to
                (16_253L to "27d75f25c55fa2880be3a6876d28acc3272b8aa5fc10053a28b7cfd22859709e"),
            "assets/grounds/font/menu/modal_base_hint_138.json" to
                (16_253L to "fe226ddd770a664d3d3964cd5f75a30d52c194f82130ed20374fa4dd36759104"),
            "assets/grounds/font/menu/modal_base_hint_139.json" to
                (16_253L to "01e370d5b8190a7378d6d2857de335bcb1b22fa13a65a5be797ed227fba47986"),
            "assets/grounds/font/menu/modal_base_label_118.json" to
                (16_253L to "aeceab548f7fd84bb3daa5669a23b635637cac71a044e5b177c2a685f5b02445"),
            "assets/grounds/font/menu/modal_base_label_119.json" to
                (16_253L to "a12fc4b38cdb54f696de47e99b00ef47fea87eeb7bb1c3618f4bf12c5e80a09a"),
            "assets/grounds/font/menu/modal_base_label_122.json" to
                (16_253L to "1465036a6bf9800dd2666e693ea0c5fe8ab71b2af1b6ac2e013086d647dff127"),
            "assets/grounds/font/menu/modal_base_label_123.json" to
                (16_253L to "3a9f4a6a6aa3614ed4ad8719914464613e0c08fbd41874269208f2d52a7eb77d"),
            "assets/grounds/font/menu/modal_base_label_124.json" to
                (16_253L to "a63ca29b853d4dfd080946208aa5239cdd96e2913ac28a77d1e404699ccff274"),
            "assets/grounds/font/menu/modal_base_section_89.json" to
                (16_252L to "94b1ea8a1e3bec441797bc44cdb6c103eaedc2ce1a78bae5b63c1d4cbf882acf"),
            "assets/grounds/font/menu/modal_base_section_90.json" to
                (16_252L to "ab92f3b06c91373da53d5a6a61afd058e00e510c39ac2b416c786985a9bbe5cb"),
            "assets/grounds/font/menu/modal_base_text_127.json" to
                (16_252L to "8c193a86ace6bfd404348b3cf396180aed076edc792d02613005f6b8be910336"),
            "assets/grounds/font/menu/modal_base_text_128.json" to
                (16_252L to "45ea673711c18f5e1d12703b01e2a1be3459508afdb0f01b598bb72d12cea370"),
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
            "assets/grounds/licenses/vanilla-settings-texture-provenance.json" to
                (5_774L to "445a79423d26b218a71628f6cb29288d3e0b855a7c9982295eeac6f6bdd7b2ea"),
            "assets/minecraft/shaders/core/gui.fsh" to
                (2_764L to "1506b3752a3cfb99e02cf3c6c5e349d5dca70e09d2ea97fe8db1eca3f201522f"),
            "assets/minecraft/shaders/core/gui.vsh" to
                (3_927L to "be1cacd587abd7e2bb3dccefc9fbdb484cc83300079958bffbd0215bd05086c8"),
        )
}
