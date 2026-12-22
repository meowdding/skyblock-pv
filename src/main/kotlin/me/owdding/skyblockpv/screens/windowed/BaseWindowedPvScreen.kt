package me.owdding.skyblockpv.screens.windowed

import com.mojang.authlib.GameProfile
import com.mojang.blaze3d.platform.InputConstants
import com.teamresourceful.resourcefulconfig.api.client.ResourcefulConfigScreen
import earth.terrarium.olympus.client.components.Widgets
import earth.terrarium.olympus.client.components.buttons.Button
import earth.terrarium.olympus.client.components.dropdown.DropdownState
import earth.terrarium.olympus.client.components.renderers.WidgetRenderers
import earth.terrarium.olympus.client.constants.MinecraftColors
import earth.terrarium.olympus.client.ui.OverlayAlignment
import earth.terrarium.olympus.client.ui.UIIcons
import earth.terrarium.olympus.client.utils.State
import kotlinx.coroutines.runBlocking
import me.owdding.lib.builder.LayoutBuilder
import me.owdding.lib.builder.LayoutFactory
import me.owdding.lib.displays.Alignment
import me.owdding.lib.displays.DisplayWidget
import me.owdding.lib.displays.Displays
import me.owdding.lib.displays.asWidget
import me.owdding.lib.extensions.getStackTraceString
import me.owdding.lib.layouts.setPos
import me.owdding.skyblockpv.SkyBlockPv
import me.owdding.skyblockpv.api.CachedApis
import me.owdding.skyblockpv.api.GardenAPI
import me.owdding.skyblockpv.api.MuseumAPI
import me.owdding.skyblockpv.api.PlayerAPI
import me.owdding.skyblockpv.api.ProfileAPI
import me.owdding.skyblockpv.api.PvAPI
import me.owdding.skyblockpv.api.StatusAPI
import me.owdding.skyblockpv.api.data.SocialEntry
import me.owdding.skyblockpv.api.data.profile.EmptySkyBlockProfile
import me.owdding.skyblockpv.api.data.profile.EmptySkyBlockProfile.Reason
import me.owdding.skyblockpv.api.data.profile.SkyBlockProfile
import me.owdding.skyblockpv.command.SkyBlockPlayerSuggestionProvider
import me.owdding.skyblockpv.config.Config
import me.owdding.skyblockpv.screens.BasePvScreen
import me.owdding.skyblockpv.screens.PvTab
import me.owdding.skyblockpv.screens.windowed.elements.ExtraConstants
import me.owdding.skyblockpv.screens.windowed.tabs.general.NetworthDisplay
import me.owdding.skyblockpv.utils.ChatUtils
import me.owdding.skyblockpv.utils.ChatUtils.sendWithPrefix
import me.owdding.skyblockpv.utils.ExtraWidgetRenderers
import me.owdding.skyblockpv.utils.PvPageState
import me.owdding.skyblockpv.utils.Utils
import me.owdding.skyblockpv.utils.Utils.asTranslated
import me.owdding.skyblockpv.utils.Utils.multiLineDisplay
import me.owdding.skyblockpv.utils.Utils.unaryPlus
import me.owdding.skyblockpv.utils.components.PvLayouts
import me.owdding.skyblockpv.utils.components.PvToast
import me.owdding.skyblockpv.utils.components.PvWidgets
import me.owdding.skyblockpv.utils.theme.PvColors
import me.owdding.skyblockpv.utils.theme.ThemeSupport
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.layouts.FrameLayout
import net.minecraft.client.gui.layouts.LayoutElement
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.network.chat.CommonComponents
import net.minecraft.util.TriState
import tech.thatgravyboat.skyblockapi.api.location.LocationAPI
import tech.thatgravyboat.skyblockapi.api.profile.profile.ProfileType
import tech.thatgravyboat.skyblockapi.helpers.McClient
import tech.thatgravyboat.skyblockapi.helpers.McFont
import tech.thatgravyboat.skyblockapi.impl.HypixelPackLoader
import tech.thatgravyboat.skyblockapi.platform.applyBackgroundBlur
import tech.thatgravyboat.skyblockapi.utils.json.Json.toPrettyString
import tech.thatgravyboat.skyblockapi.utils.text.Text
import tech.thatgravyboat.skyblockapi.utils.text.TextColor
import tech.thatgravyboat.skyblockapi.utils.text.TextProperties.stripped
import tech.thatgravyboat.skyblockapi.utils.text.TextStyle.color
import tech.thatgravyboat.skyblockapi.utils.text.TextStyle.underlined
import tech.thatgravyboat.skyblockapi.utils.text.TextUtils.splitLines
import java.nio.file.Files
import java.util.concurrent.CompletableFuture

//? < 26.3
//import net.minecraft.util.Util

private const val ASPECT_RATIO = 16.0 / 9.0

abstract class BaseWindowedPvScreen(name: String, gameProfile: GameProfile, profile: SkyBlockProfile?) : BasePvScreen(name, gameProfile, profile) {

    override val uiWidth get() = (uiHeight * ASPECT_RATIO).toInt()
    override val uiHeight get() = (this.height * 0.65).toInt()
    var uiX: Int = 0
        private set
    var uiY: Int = 0
        private set
    abstract val tab: PvTab

    override fun init() {
        val bg = Displays.background(ThemeSupport.texture(SkyBlockPv.backgroundTexture), uiWidth, uiHeight).asWidget()

        FrameLayout.centerInRectangle(bg, 0, 0, this.width, this.height)
        bg.applyLayout()

        uiX = bg.x
        uiY = bg.y

        when (val profile = profile) {
            is EmptySkyBlockProfile if profile.reason == Reason.LOADING -> addLoader()
            is EmptySkyBlockProfile if profile.reason == Reason.NO_PROFILES -> addNoProfiles()
            is EmptySkyBlockProfile if profile.reason == Reason.ERROR -> addParsingError(profile.throwable!!)
        }
        createTopRow(bg).applyLayout(5, 5)

        if (!isProfileInitialized()) return
        initedWithProfile = true

        try {
            create(bg)
        } catch (e: Exception) {
            SkyBlockPv.error("Failed to display profile ${this::class.simpleName} from player ${gameProfile.name} (${gameProfile.id}) and profile ${profile.id.name}")

            val errorWidget = PvLayouts.vertical {
                val text = "widgets.error.stacktrace".asTranslated(
                    name,
                    gameProfile.name,
                    gameProfile.id,
                    profile.id.name,
                    e.javaClass.name,
                    e.message,
                    e.getStackTraceString(7),
                )

                SkyBlockPv.error("Failed to build screen ${this.javaClass.simpleName}! ($name - $gameProfile)", e)

                text.splitLines().forEach {
                    widget(PvWidgets.text(it).withCenterAlignment().withSize(uiWidth, 10))
                }
            }
            FrameLayout.centerInRectangle(errorWidget, 0, 0, this.width, this.height)
            errorWidget.applyLayout()
        }

        createTabs().applyLayout(bg.x + 20, bg.y - 22)
        val searchBox = createSearch(bg)
        searchBox.applyLayout()
        createProfileDropdown(bg).let {
            it.applyLayout()

            if (!Config.socials) return@let
            val availableWidth = searchBox.x - (it.x + it.width) - 5
            val socialsWidth = availableWidth.coerceIn(0, 100)
            val button = createSocialDropdown(socialsWidth)
            button.setPosition(it.x + it.width + 5, it.y)
            button.applyLayout()
        }

        // Only add the Title if theres enough width
        val maxLeft = 100 + if (Config.socials) 105 else 0
        val maxRight = 120
        val maxInwardsThing = maxOf(maxLeft, maxRight)

        val titleWidth = McFont.width(this.tabTitle)

        if (this.uiWidth > (maxInwardsThing * 2) + titleWidth + 20) {
            renderables.add(
                PvWidgets.text(this.tabTitle).withCenterAlignment().withSize(this.uiWidth, 20).withPosition(bg.x, bg.bottom + 2),
            )
        }
    }

    private fun addNoProfiles() {
        val errorWidget = PvLayouts.vertical(alignment = 0.5f) {
            display("widgets.error.no_profiles".asTranslated(gameProfile.name).multiLineDisplay(Alignment.CENTER))
        }

        FrameLayout.centerInRectangle(errorWidget, 0, 0, this.width, this.height)
        errorWidget.applyLayout()
    }

    private fun addParsingError(throwable: Throwable) {
        SkyBlockPv.error("Failed to parse profile!", throwable)

        val errorWidget = PvLayouts.vertical {
            val text = "widgets.error.parsing_error".asTranslated(
                name,
                gameProfile.name,
                gameProfile.id,
                McClient.version,
                SkyBlockPv.VERSION,
                throwable.javaClass.name,
                throwable.message,
                throwable.getStackTraceString(7),
            )

            text.splitLines().forEach {
                widget(PvWidgets.text(it).withCenterAlignment().withSize(uiWidth, 10))
            }
        }
        FrameLayout.centerInRectangle(errorWidget, 0, 0, this.width, this.height)
        errorWidget.applyLayout()
    }

    private fun createTopRow(bg: DisplayWidget) = PvLayouts.horizontal(5) {
        createUserRow()
        if (SkyBlockPv.isDevMode) createDevRow(bg)
    }

    private fun LayoutBuilder.createUserRow() = horizontal(5) {
        val settingsButton = Widgets.button {
            it.withTexture(null)
            it.withRenderer(WidgetRenderers.icon<AbstractWidget>(SkyBlockPv.olympusId("icons/edit")).withColor(MinecraftColors.WHITE))
            it.withSize(20, 20)
            it.withTooltip(+"widgets.open_settings")
            it.withCallback { McClient.setScreenAsync { ResourcefulConfigScreen.getFactory(SkyBlockPv.MOD_ID).apply(this@BaseWindowedPvScreen) } }
        }

        val themeSwitcher = Widgets.button {
            it.withTexture(null)
            it.withRenderer(WidgetRenderers.icon<AbstractWidget>(UIIcons.EYE_DROPPER).withColor(MinecraftColors.WHITE))
            it.withSize(20, 20)
            it.withTooltip("widgets.theme_switcher".asTranslated(ThemeSupport.currentTheme.translation))
            it.withCallback {
                ThemeSupport.nextTheme()
                safelyRebuild()
                SkyBlockPv.config.save()
            }
        }

        val applyPackButton = Widgets.button {
            it.withTexture(null)
            it.withRenderer(WidgetRenderers.icon<AbstractWidget>(UIIcons.DOWNLOAD).withColor(MinecraftColors.WHITE))
            it.withSize(20, 20)
            it.withTooltip(+"widgets.pack_button")
            it.withCallback {
                HypixelPackLoader.downloadAndApplyStablePack()
            }
        }

        widget(settingsButton)
        widget(themeSwitcher)
        if (!LocationAPI.isOnSkyBlock) widget(applyPackButton)
    }

    private fun LayoutBuilder.createDevRow(bg: DisplayWidget) = horizontal(5) {
        // Useful for hotswaps
        val refreshButton = Button().withRenderer(WidgetRenderers.text(Text.of("Refresh Screen"))).withSize(60, 20).withTexture(ExtraConstants.BUTTON_DARK)
            .withCallback { this@BaseWindowedPvScreen.safelyRebuild() }

        val hoverText = Text.multiline(
            "Screen: ${this@BaseWindowedPvScreen.width}x${this@BaseWindowedPvScreen.height}",
            "UI: ${uiWidth}x${uiHeight}",
            "BG: ${bg.width}x${bg.height}",
        )
        val screenSizeText = Button().withRenderer(WidgetRenderers.text(Text.of("Screen Size"))).withSize(60, 20).withTexture(ExtraConstants.BUTTON_DARK)
            .withCallback { McClient.self.keyboardHandler.clipboard = hoverText.stripped }.withTooltip(hoverText)

        val saveButton = Button().withRenderer(WidgetRenderers.text(Text.of("Save Profiles"))).withSize(60, 20).withTexture(ExtraConstants.BUTTON_DARK)
            .withCallback { saveProfiles() }

        val clearCache = Button().withRenderer(WidgetRenderers.text(Text.of("Clear Cache"))).withSize(60, 20).withTexture(ExtraConstants.BUTTON_DARK)
            .withCallback(CachedApis::clearCaches)

        val networthDebug = Button().withRenderer(WidgetRenderers.text(Text.of("Networth"))).withSize(60, 20).withTexture(ExtraConstants.BUTTON_DARK)
            .withCallback { McClient.clipboard = NetworthDisplay.networthDebug(profile).joinToString("\n") }

        val saveRawDropdown = Widgets.dropdown(
            DropdownState.empty(),
            CachedApis.entries,
            { Text.of(it.toString()) },
            { button ->
                button.withSize(60, 20)
                button.withRenderer(WidgetRenderers.text(Text.of("Save Raw")))
            },
            { builder ->
                builder.withCallback { endpoint ->
                    if (endpoint == null) return@withCallback
                    CompletableFuture.runAsync {
                        runBlocking {
                            val path = when (endpoint) {
                                CachedApis.PROFILE -> ProfileAPI.path(gameProfile.id)
                                CachedApis.GARDEN -> GardenAPI.path(profile)
                                CachedApis.MUSEUM -> MuseumAPI.path(profile)
                                CachedApis.STATUS -> StatusAPI.path(gameProfile.id)
                                CachedApis.PLAYER -> PlayerAPI.path(gameProfile.id)
                            }

                            val response = PvAPI.get(path, "save_raw")
                            if (response != null) {
                                val idSuffix = if (endpoint == CachedApis.GARDEN || endpoint == CachedApis.MUSEUM) profile.id.id else gameProfile.id
                                val file = SkyBlockPv.configDir.resolve("raw/${endpoint.name.lowercase()}/$idSuffix.json")
                                Files.createDirectories(file.parent)
                                Files.writeString(file, response.first.toPrettyString())
                                ChatUtils.chat("Raw response saved to ${file.fileName}")
                            } else {
                                ChatUtils.chat("Failed to fetch raw response for ${endpoint.name}.")
                            }
                        }
                    }
                }
                builder.withAlignment(OverlayAlignment.BOTTOM_LEFT)
            },
        ).apply {
            withTexture(ExtraConstants.BUTTON_DARK)
        }

        widget(refreshButton)
        widget(screenSizeText)
        // widget(saveButton) Formatted Saving doesnt work with the "new" load system
        widget(clearCache)
        widget(networthDebug)
        widget(saveRawDropdown)
    }

    private fun createTabs() = PvLayouts.horizontal(2) {
        // as you can see, maya has no idea what she is doing
        PvTab.entries.forEach { tab ->
            if (tab.getTabState(profile) == TriState.FALSE) return@forEach
            if (!tab.canDisplay(profile)) return@forEach

            val button = Button()
            button.setSize(20, 31)
            button.withTexture(null)
            if (!tab.isSelected()) {
                button.withCallback { Utils.openTab(tab, gameProfile, profile) }
            }
            button.withRenderer(
                WidgetRenderers.layered(
                    WidgetRenderers.sprite(if (tab.isSelected()) ExtraConstants.TAB_TOP_SELECTED else ExtraConstants.TAB_TOP),
                    WidgetRenderers.padded(
                        4 - (1.takeIf { tab.isSelected() } ?: 0), 0, 9, 0,
                        WidgetRenderers.center(16, 16) { gr, ctx, _ -> gr.item(tab.getIcon(gameProfile), ctx.x, ctx.y) },
                    ),
                ),
            )
            button.withTooltip(+"tab.${tab.name.lowercase()}")
            widget(button)
        }
    }


    private var coopDropdownVisible = false
    private fun createSearch(bg: DisplayWidget): LayoutElement {
        var width = 100

        return LayoutFactory.horizontal {
            val coopDropdown = Button().apply {
                withSize(12, 20)
                withTexture(null)
                withRenderer(
                    WidgetRenderers.padded(
                        4, 0, 4, 0,
                        WidgetRenderers.icon<AbstractWidget>(UIIcons.CHEVRON_UP).withColor(MinecraftColors.WHITE),
                    ),
                )
                withTooltip(+"widgets.coop_search_tooltip")
                withCallback {
                    coopDropdownVisible = !coopDropdownVisible
                    safelyRebuild()
                }
            }

            val usernameState = State.of(gameProfile.name)
            val username = Widgets.autocomplete<String>(usernameState) { box ->
                box.withEnterCallback {
                    Utils.fetchGameProfile(box.value) { profile ->
                        profile?.let { Utils.openPv(it) }
                    }
                }
                box.withTexture(ExtraConstants.TEXTBOX)
            }
            username.withAlwaysShow(true)
            username.withSuggestions { SkyBlockPlayerSuggestionProvider.getSuggestions(it) }
            username.withPlaceholder((+"widgets.username_input").stripped)
            username.withSize(width, 20)


            val coopMemberDropdownState = DropdownState(null, State.of(profile.userId), true)
            val coopMemberDropdown = Widgets.dropdown(
                coopMemberDropdownState,
                profile.coopMembers.keys.toList(),
                { _ -> CommonComponents.EMPTY },
                { button ->
                    button.withSize(width, 20)
                    button.withRenderer(
                        WidgetRenderers.text<Button>(
                            Text.of {
                                color = PvColors.WHITE
                                append("◆ ")
                                append(gameProfile.name)
                            },
                        ).withPadding(4, 6),
                    )
                },
                { builder ->
                    builder.withCallback { coopProfile ->
                        val profile = profile.coopMembers[coopProfile]

                        if (profile == null) {
                            Text.of("Unknown member!") { color = TextColor.RED }.sendWithPrefix()
                            return@withCallback
                        }

                        val gameProfile = profile.getNow(null)
                        if (gameProfile != null) {
                            Utils.preferredProfileId = this@BaseWindowedPvScreen.profile.id.id
                            Utils.openPv(gameProfile)
                        } else if (profile.isCompletedExceptionally) {
                            Text.of("Failed to fetch username!").sendWithPrefix()
                        } else {
                            Text.of("Still fetching!").sendWithPrefix()
                        }

                    }

                    val loadingRenderer = WidgetRenderers.text<Button>(Text.of("Loading...") { this.color = TextColor.RED })
                        .withLeftAlignment()
                        .withPadding(0, 4)
                    val failedToLoad = WidgetRenderers.text<Button>(Text.of("Error!") { this.color = TextColor.RED })
                        .withLeftAlignment()
                        .withPadding(0, 4)
                    builder.withEntryRenderer { id ->
                        val future = profile.coopMembers[id] ?: return@withEntryRenderer WidgetRenderers.text<Button>(
                            Text.of("Unknown!") {
                                this.color = TextColor.DARK_RED
                            },
                        ).withLeftAlignment().withPadding(0, 4)
                        val widgetRenderer = future.thenApply { profile ->
                            if (profile == null) return@thenApply null

                            WidgetRenderers.text<Button>(
                                Text.of {
                                    color = PvColors.WHITE
                                    if (id == profile) {
                                        underlined = true
                                        append("◆ ")
                                    } else {
                                        append("◇ ")
                                    }
                                    append(profile.name.toString())
                                },
                            ).withLeftAlignment().withPadding(0, 4)
                        }

                        ExtraWidgetRenderers.supplied {
                            widgetRenderer.getNow(loadingRenderer) ?: failedToLoad
                        }
                    }
                    builder.withAlignment(OverlayAlignment.TOP_LEFT)
                },
            ).apply {
                withTexture(ExtraConstants.BUTTON_DARK)
                setPosition(bg.x, bg.y + bg.height)
            }

            if (profile.coopMembers.isNotEmpty()) {
                widget(coopDropdown)
                spacer(5)
                width += coopDropdown.width + 5
            }
            if (coopDropdownVisible) {
                widget(coopMemberDropdown)
                McClient.runNextTick {
                    coopMemberDropdown.mouseClicked(MouseButtonEvent(coopMemberDropdown.x + 1.0, coopMemberDropdown.y + 1.0, MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false)
                }
                coopDropdownVisible = false
            } else widget(username)

        }.setPos(bg.x + bg.width - width, bg.y + bg.height)
    }

    private fun createProfileDropdown(bg: DisplayWidget): LayoutElement {
        val width = 100

        val dropdownState = DropdownState.of(profile)
        val dropdown = Widgets.dropdown(
            dropdownState,
            profiles,
            { profile ->
                Text.of {
                    color = PvColors.WHITE
                    if (profile.selected) {
                        underlined = true
                        append("◆ ")
                    } else {
                        append("◇ ")
                    }
                    append(profile.id.name)
                    append(
                        when (profile.profileType) {
                            ProfileType.NORMAL -> ""
                            ProfileType.BINGO -> " §9Ⓑ"
                            ProfileType.IRONMAN -> " ♻"
                            ProfileType.STRANDED -> " §a☀"
                            ProfileType.UNKNOWN -> " §c§ka"
                        },
                    )
                }
            },
            { button -> button.withSize(width, 20) },
            { builder ->
                builder.withCallback { profile ->
                    this.profile = profile ?: return@withCallback
                    this.onProfileSwitch(profile)
                    this.safelyRebuild()
                }
                builder.withAlignment(OverlayAlignment.TOP_LEFT)
            },
        ).apply {
            withTexture(ExtraConstants.BUTTON_DARK)
            setPosition(bg.x, bg.y + bg.height)
        }

        return dropdown
    }

    private fun createSocialDropdown(dropdownWidth: Int): LayoutElement {
        val source = "?utm_source=SkyBlockPv"
        val entries = listOf(
            SocialEntry("SkyCrypt", "https://sky.shiiyu.moe/stats/${gameProfile.name}/${profile.id.name}$source"),
            SocialEntry("EliteSkyBlock", "https://eliteskyblock.com/@${gameProfile.name}/${profile.id.name}$source"),
            *PlayerAPI.getCached(gameProfile.id)?.socials?.map { it.key.toEntry(it.value) }.orEmpty().toTypedArray(),
        )

        val button = Widgets.dropdown(
            DropdownState.empty(),
            entries,
            { Text.of(it.name) },
            { button ->
                button.withSize(dropdownWidth, 20)
                button.withRenderer(WidgetRenderers.text(+"widgets.socials"))
            },
            { builder ->
                builder.withCallback {
                    if (it == null) return@withCallback
                    if (it.shouldCopy) {
                        McClient.clipboard = it.url
                        PvToast.addSocialsCopiedToast(it.url)
                    } else {
                        McClient.openUri(it.url)
                    }
                }
                builder.withAlignment(OverlayAlignment.TOP_LEFT)
            },
        ).apply {
            withTexture(ExtraConstants.BUTTON_DARK)
        }

        return button
    }

    override fun extractBackground(guiGraphics: GuiGraphicsExtractor/*, mouseX: Int, mouseY: Int, partialTick: Float*/) {
        if (ThemeSupport.currentTheme.backgroundBlur) {
            guiGraphics.applyBackgroundBlur()
            this.extractTransparentBackground(guiGraphics)
        } else {
            this.extractTransparentBackground(guiGraphics)
        }
    }

    open fun toTabState(): PvPageState = this.tab
}
