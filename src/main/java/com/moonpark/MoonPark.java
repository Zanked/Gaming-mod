package com.moonpark;

import com.moonpark.block.CrtTvBlock;
import com.moonpark.block.CrtTvBlockEntity;
import com.moonpark.net.Network;
import com.moonpark.server.ServerGame;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** "Лунный парк": a co-op PS1-style horror game played on a CRT TV inside Minecraft. */
@Mod(MoonPark.MODID)
public final class MoonPark {
    public static final String MODID = "moonpark";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    public static final DeferredBlock<CrtTvBlock> CRT_TV = BLOCKS.register("crt_tv",
            () -> new CrtTvBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(1.5f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .lightLevel(state -> 5)));

    public static final DeferredItem<BlockItem> CRT_TV_ITEM = ITEMS.registerSimpleBlockItem("crt_tv", CRT_TV);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrtTvBlockEntity>> CRT_TV_BE =
            BLOCK_ENTITIES.register("crt_tv",
                    () -> BlockEntityType.Builder.of(CrtTvBlockEntity::new, CRT_TV.get()).build(null));

    public MoonPark(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(Network::register);
        modBus.addListener(MoonPark::addToCreativeTabs);

        NeoForge.EVENT_BUS.addListener(ServerGame::onServerTick);
        NeoForge.EVENT_BUS.addListener(ServerGame::onLogout);
        NeoForge.EVENT_BUS.addListener(ServerGame::onServerStopping);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(CRT_TV_ITEM.get());
        }
    }
}
