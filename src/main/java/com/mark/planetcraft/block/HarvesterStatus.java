package com.mark.planetcraft.block;

import net.minecraft.network.chat.Component;

public enum HarvesterStatus {
    STOPPED, FLYING, NO_LAUNCHER, NO_HARVESTER, NO_CARD, NOT_SCANNED, WRONG_TIER, NO_FUEL, NO_NETWORK, STORAGE_FULL, EXHAUSTED, COOLDOWN, COLLECTING,
    READY, CONFIRM, DEVOURING, ON_TARGET, NO_RACK, DESTROYED;

    public Component text() {
        return Component.translatable("planetcraft.harvester.status." + name().toLowerCase(java.util.Locale.ROOT));
    }
}
