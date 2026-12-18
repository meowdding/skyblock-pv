package me.owdding.skyblockpv.screens.windowed.tabs.inventory

import com.mojang.authlib.GameProfile
import me.owdding.lib.builder.DisplayFactory
import me.owdding.lib.displays.Alignment
import me.owdding.lib.displays.Display
import me.owdding.lib.displays.DisplayWidget
import me.owdding.lib.displays.Displays
import me.owdding.lib.displays.withTooltip
import me.owdding.lib.repo.AccessoryFamily
import me.owdding.lib.repo.AccessoryRepoData
import me.owdding.lib.repo.AccessoryRepoData.isDisallowed
import me.owdding.skyblockpv.api.data.profile.SkyBlockProfile
import me.owdding.skyblockpv.data.repo.AccessoryPowerCalculator
import me.owdding.skyblockpv.screens.windowed.tabs.base.GroupedScreen
import me.owdding.skyblockpv.utils.Utils
import me.owdding.skyblockpv.utils.theme.PvColors
import net.minecraft.client.gui.layouts.Layout
import net.minecraft.util.ARGB
import net.minecraft.world.item.Items
import tech.thatgravyboat.skyblockapi.api.data.SkyBlockRarity
import tech.thatgravyboat.skyblockapi.api.datatype.DataTypes
import tech.thatgravyboat.skyblockapi.api.datatype.getData
import tech.thatgravyboat.skyblockapi.utils.extentions.cleanName
import tech.thatgravyboat.skyblockapi.utils.extentions.getLore
import tech.thatgravyboat.skyblockapi.utils.extentions.getRawLore
import tech.thatgravyboat.skyblockapi.utils.extentions.stripColor
import tech.thatgravyboat.skyblockapi.utils.extentions.toFormattedString
import tech.thatgravyboat.skyblockapi.utils.extentions.toTitleCase
import tech.thatgravyboat.skyblockapi.utils.text.Text
import tech.thatgravyboat.skyblockapi.utils.text.TextBuilder.append
import tech.thatgravyboat.skyblockapi.utils.text.TextColor
import tech.thatgravyboat.skyblockapi.utils.text.TextStyle.color
import tech.thatgravyboat.skyblockapi.utils.text.TextStyle.shadowColor

class AccessoryScreen(gameProfile: GameProfile, profile: SkyBlockProfile? = null) :
    BaseInventoryScreen(gameProfile, profile),
    GroupedScreen<AccessoryScreen.Companion.Filter, SkyBlockRarity, Pair<AccessoryFamily?, AccessoryPowerCalculator.Accessory?>> {

    override var query: String? = null
    override var filter: Filter = Filter.ALL
    override val noMatchFoundText: String = "No Accessory matches the input!"

    override val Pair<AccessoryFamily?, AccessoryPowerCalculator.Accessory?>.group: SkyBlockRarity?
        get() {
            val rarity = runCatching { second?.item?.getData(DataTypes.RARITY) }.getOrNull()
            if (rarity != null) return rarity

            val maxTierItem = first?.tiers?.lastOrNull()?.items?.firstOrNull()?.toItem()
            return runCatching { maxTierItem?.getData(DataTypes.RARITY) }.getOrNull()
        }


    override fun filterEntries(): Collection<Filter> = Filter.entries
    override fun Filter.display(): String = this.display
    override fun SkyBlockRarity.compareTo(other: SkyBlockRarity): Int = this.ordinal - other.ordinal

    override fun Filter.doesDisplay(data: Pair<AccessoryFamily?, AccessoryPowerCalculator.Accessory?>): Boolean {
        val (family, accessory) = data
        val hasFamily = family != null && AccessoryPowerCalculator.hasFamily(profile, family)
        val isMaxTier = family != null && accessory != null && accessory.skyblockId in family.tiers.last()

        return when (this) {
            Filter.ALL -> true
            Filter.OWNED -> accessory != null || hasFamily
            Filter.MISSING -> family != null && !hasFamily
            Filter.UPGRADABLE -> hasFamily && !isMaxTier
            Filter.MAXED -> isMaxTier
        }
    }

    override fun matchesSearch(data: Pair<AccessoryFamily?, AccessoryPowerCalculator.Accessory?>): Boolean {
        val (family, accessory) = data
        val query = query
        if (query == null) return true
        return buildList {
            add(accessory?.item?.cleanName)
            addAll(accessory?.item?.getRawLore().orEmpty())
            add(accessory?.family?.family)
            add(accessory?.rarity?.displayName)

            add(family?.family)
        }.filterNotNull().map { it.stripColor() }.any { it.contains(query, ignoreCase = true) }
    }

    override fun getData(): List<Pair<AccessoryFamily?, AccessoryPowerCalculator.Accessory?>> {
        val accessories = profile.inventory?.talismans?.flatten()?.filterNot { it.isEmpty }?.map { acc ->
            AccessoryPowerCalculator.Accessory(acc).let { it.family to it }
        } ?: emptyList()

        val missingAccessories = AccessoryRepoData.families.toList()
            .filterNot { isDisallowed(it.second) || it.second in accessories.map { acc -> acc.first } }
            .map { it.second to null }

        return buildList {
            addAll(accessories)
            addAll(missingAccessories)
        }
    }

    override fun getColor(group: SkyBlockRarity?, data: Pair<AccessoryFamily?, AccessoryPowerCalculator.Accessory?>): Int {
        val baseColor = group?.color ?: -1

        if (data.first != null && AccessoryPowerCalculator.hasFamily(profile, data.first!!)) return ARGB.scaleRGB(baseColor, 0.65f)

        if (data.first != null && data.second != null && data.second!!.skyblockId in data.first!!.tiers.last()) return baseColor

        return ARGB.scaleRGB(baseColor, 0.75f)
    }

    override fun toDisplay(
        group: SkyBlockRarity?,
        data: Pair<AccessoryFamily?, AccessoryPowerCalculator.Accessory?>,
    ): Display {
        val (family, accessory) = data

        val item = accessory?.item
            ?: family?.tiers?.last()?.let {
                it.items.toList()[((System.currentTimeMillis() / 3500) % it.items.size).toInt()].toItem()
            } ?: Utils.failedTestBlockStack() // Shouldn't happen?

        return Displays.supplied {
            Displays.item(
                when {
                    accessory == null && filter != Filter.MISSING -> Items.DYE.gray.defaultInstance
                    else -> item
                },
            ).withTooltip {
                add(item.hoverName)
                item.getLore().forEach { add(it) }
            }
        }
    }

    override fun getExtraLine(): Display? {
        val maxwell = profile.maxwell ?: return null

        val display = profile.accessoryPower.thenApply { (accessoryPower, breakdown) ->
            Displays.text(
                Text.of("Accessory Power: ${accessoryPower.toFormattedString()}") {
                    color = PvColors.DARK_GRAY
                    shadowColor = null
                },
            ).withTooltip(breakdown)
        }
        val loadingDisplay = Displays.text(
            Text.of("Accessory Power: ") {
                color = PvColors.DARK_GRAY
                shadowColor = null
                append("Loading...", TextColor.RED)
            },
        )

        return DisplayFactory.vertical(alignment = Alignment.CENTER) {
            display(Displays.supplied { display.getNow(loadingDisplay) })

            string("Selected Power: ${maxwell.selectedPower.toTitleCase()}") {
                color = PvColors.DARK_GRAY
                shadowColor = null
            }
        }
    }

    override fun getLayout(bg: DisplayWidget): Layout = createLayout(bg)

    companion object {
        enum class Filter(val display: String) {
            ALL("All"),
            OWNED("Owned"),
            MISSING("Missing"),
            UPGRADABLE("Upgradable"),
            MAXED("Maxed"),
        }
    }
}
