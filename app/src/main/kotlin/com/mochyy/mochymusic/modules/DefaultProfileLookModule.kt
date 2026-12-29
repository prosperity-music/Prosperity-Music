package com.mochyy.mochymusic.modules

import com.mochyy.mochymusic.module.LookModule
import com.mochyy.mochymusic.module.ModuleFeature
import com.mochyy.mochymusic.module.ModuleHost
import com.mochyy.mochymusic.module.ModuleInfo
import com.mochyy.mochymusic.modules.skin.ModuleSkin
import com.mochyy.mochymusic.modules.skin.PageBlock
import com.mochyy.mochymusic.modules.skin.SkinCarouselMotion
import com.mochyy.mochymusic.modules.skin.SkinPage
import com.mochyy.mochymusic.modules.skin.SkinSource

/**
 * Preinstalled default Profile Look module. Keeps the current Prosperity Music card/button UI
 * active by default; installing any new .zip Look module that replaces "profile" overrides it.
 */
internal class DefaultProfileLookModule : LookModule, SkinSource {

    override val info = ModuleInfo(
        id = Id,
        name = "Prosperity Default Profile",
        version = "1.0.0",
        description = "Default Prosperity Music profile cards, auto-carousel, and pills look.",
        author = "Prosperity Music",
    )

    override val adds: Set<ModuleFeature> = setOf(ModuleFeature.Look)

    override val look: Map<String, String> = emptyMap()

    override fun attach(host: ModuleHost) = Unit

    override val skin: ModuleSkin = ModuleSkin(
        moduleId = Id,
        moduleName = info.name,
        players = emptyList(),
        font = null,
        pages = listOf(
            SkinPage(
                id = "default_profile",
                title = "{displayName}",
                replaces = listOf("profile"),
                header = false,
                blocks = listOf(
                    PageBlock.ProfileHero(),
                    PageBlock.ProfileStatsPills(),
                    PageBlock.ProfileCarousel(carouselMotion = SkinCarouselMotion()),
                    PageBlock.ProfileBentoGrid(),
                ),
            ),
        ),
        files = null,
        base = null,
    )

    companion object {
        const val Id = "prosperity_default_profile"
    }
}
