package com.mochyy.mochymusic.ui.screens.social

import com.mochyy.mochymusic.modules.skin.PageBlock
import com.mochyy.mochymusic.modules.skin.SkinParser
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileLayoutConfigTest {

    @Test
    fun `SkinParser parses profile blocks with JSON motion wrapper`() {
        val pagesJson = """
            [
              {
                "id": "custom_profile",
                "title": "{displayName}",
                "replaces": ["profile"],
                "blocks": [
                  {
                    "type": "profile_carousel",
                    "id": "hero_carousel",
                    "enter": { "type": "slide_up", "durationMs": 450, "delayMs": 50 },
                    "transform": { "offsetX": 10, "offsetY": -4, "movable": true },
                    "carouselMotion": { "autoScroll": true, "intervalMs": 3200, "direction": "right" }
                  },
                  {
                    "type": "profile_bento_grid",
                    "columns": 2,
                    "cards": ["liked", "downloads"]
                  },
                  {
                    "type": "profile_button",
                    "action": "soundtracks",
                    "text": "Open Soundtracks",
                    "colors": ["#F43F5E"],
                    "corner": 24
                  },
                  {
                    "type": "profile_card",
                    "card": "recap",
                    "title": "My Recap",
                    "height": 140
                  }
                ]
              }
            ]
        """.trimIndent()
        val skin = SkinParser.parse(
            moduleId = "test_profile_skin",
            moduleName = "Test Profile Skin",
            player = null,
            font = null,
            pages = Json.parseToJsonElement(pagesJson),
            files = null,
            base = null,
        )
        assertNotNull(skin)
        val page = skin!!.pages.first()
        assertTrue("profile" in page.replaces)
        val first = page.blocks[0] as PageBlock.MotionWrapper
        assertEquals("slide_up", first.enter.type)
        assertEquals(450, first.enter.durationMs)
        assertTrue(first.transform.movable)
        assertEquals(10f, first.transform.offsetX)
        val carousel = first.inner as PageBlock.ProfileCarousel
        assertEquals(3200, carousel.carouselMotion.intervalMs)
        assertEquals("right", carousel.carouselMotion.direction)
        val bento = page.blocks[1] as PageBlock.ProfileBentoGrid
        assertEquals(listOf("liked", "downloads"), bento.cards)
        val btn = page.blocks[2] as PageBlock.ProfileButton
        assertEquals("soundtracks", btn.action)
        assertEquals("Open Soundtracks", btn.text)
        val card = page.blocks[3] as PageBlock.ProfileCard
        assertEquals("recap", card.card)
        assertEquals("My Recap", card.title)
    }
}
