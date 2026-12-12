package com.moonpark.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** The only client entry point referenced from common code (called on the logical client only). */
public final class ClientAccess {
    private ClientAccess() {}

    public static void openGame(BlockPos console) {
        Minecraft.getInstance().setScreen(new GameScreen(console));
    }
}
