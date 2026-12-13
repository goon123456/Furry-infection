package com.latexoutbreak.compat;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.block.GooCrystalBlock;
import com.latexoutbreak.entity.LatexBeast;
import com.latexoutbreak.facility.BigDoorBlock;
import com.latexoutbreak.facility.HatchBlock;
import com.latexoutbreak.facility.SlidingDoorBlock;
import com.latexoutbreak.infection.Infection;
import com.latexoutbreak.infection.InfectionData;
import com.latexoutbreak.infection.Strain;
import com.latexoutbreak.lab.CentrifugeBlockEntity;
import com.latexoutbreak.lab.CryoChamberBlock;
import com.latexoutbreak.lab.CryoChamberBlockEntity;
import com.latexoutbreak.power.BreakerBlock;
import com.latexoutbreak.power.GeneratorBlockEntity;
import com.latexoutbreak.power.Links;
import com.latexoutbreak.power.PowerConsumer;
import com.latexoutbreak.power.PowerGrid;
import com.latexoutbreak.security.AlarmBlock;
import com.latexoutbreak.security.CardReaderBlock;
import com.latexoutbreak.security.Clearance;
import com.latexoutbreak.security.KeypadBlock;
import com.latexoutbreak.security.SecureAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade tooltips (only loaded when Jade is installed): door state and keycard clearance, power, generator fuel,
 * centrifuge progress, what's frozen in a cryo pod, goo crystal growth, whether a creature will attack you, and how
 * far along another player's infection is.
 */
@WailaPlugin(LatexOutbreak.MOD_ID)
public class JadeCompat implements IWailaPlugin {
    private static final ResourceLocation BLOCKS = LatexOutbreak.id("blocks");
    private static final ResourceLocation POWER = LatexOutbreak.id("power");
    private static final ResourceLocation CREATURES = LatexOutbreak.id("creatures");
    private static final ResourceLocation INFECTION = LatexOutbreak.id("infection");

    @Override
    public void register(IWailaCommonRegistration reg) {
        reg.registerBlockDataProvider(PowerData.INSTANCE, Block.class);
        reg.registerEntityDataProvider(InfectionData_.INSTANCE, Player.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration reg) {
        reg.registerBlockComponent(BlockInfo.INSTANCE, Block.class);
        reg.registerBlockComponent(PowerInfo.INSTANCE, Block.class);
        reg.registerEntityComponent(CreatureInfo.INSTANCE, LivingEntity.class);
        reg.registerEntityComponent(PlayerInfo.INSTANCE, Player.class);
    }

    private static boolean ours(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(LatexOutbreak.MOD_ID);
    }

    private static Component key(String name, Object... args) {
        return Component.translatable("jade.latexoutbreak." + name, args);
    }

    private static Component onOff(boolean on) {
        return key(on ? "on" : "off").copy().withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    // ---- blocks ----------------------------------------------------------------------------------

    /** Everything that can be read from the block state and synced block entity data. */
    private enum BlockInfo implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            BlockState state = accessor.getBlockState();
            Block block = state.getBlock();
            if (!ours(block)) return;
            boolean door = block instanceof BigDoorBlock || block instanceof SlidingDoorBlock || block instanceof HatchBlock;
            if (door && state.hasProperty(BigDoorBlock.OPEN)) {
                boolean open = state.getValue(BigDoorBlock.OPEN);
                tooltip.add(key(open ? "open" : "closed").copy().withStyle(open ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
            boolean secure = block instanceof BigDoorBlock big ? big.secure()
                    : block instanceof SlidingDoorBlock sliding ? sliding.needsKeycard()
                    : block instanceof CardReaderBlock || block instanceof KeypadBlock;
            if (secure && state.hasProperty(SecureAccess.CLEARANCE)) {
                tooltip.add(key("clearance", Clearance.of(state.getValue(SecureAccess.CLEARANCE)).title()));
            }
            if (block instanceof BreakerBlock) tooltip.add(key("breaker", onOff(state.getValue(BreakerBlock.ON))));
            if (block instanceof AlarmBlock && state.getValue(AlarmBlock.ACTIVE)) {
                tooltip.add(key("lockdown").copy().withStyle(ChatFormatting.RED));
            }
            if (block instanceof GooCrystalBlock) {
                tooltip.add(key("growth", state.getValue(GooCrystalBlock.AGE) + 1, 4));
            }
            if (block instanceof CryoChamberBlock
                    && accessor.getLevel().getBlockEntity(CryoChamberBlock.master(state, accessor.getPosition())) instanceof CryoChamberBlockEntity cryo) {
                Entity mob = cryo.renderMob();
                tooltip.add(mob != null ? key("cryo_holding", mob.getDisplayName()) : key("cryo_empty").copy().withStyle(ChatFormatting.GRAY));
            }
            CompoundTag data = accessor.getServerData();
            if (data.contains("Spin")) {
                int left = data.getInt("Spin");
                tooltip.add(left > 0 ? key("spinning", 100 - left * 100 / CentrifugeBlockEntity.SPIN_TICKS)
                        : key("idle").copy().withStyle(ChatFormatting.GRAY));
            }
            if (data.contains("Fuel")) {
                if (data.getBoolean("Backup")) tooltip.add(key("battery", data.getInt("Battery")));
                else tooltip.add(key("fuel", data.getInt("Fuel")));
                if (data.getBoolean("Broken")) tooltip.add(key("broken").copy().withStyle(ChatFormatting.RED));
            }
        }

        @Override
        public ResourceLocation getUid() { return BLOCKS; }
    }

    /** Is this device on a breaker, and is that breaker live? (Unlinked devices just work.) */
    private enum PowerInfo implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!ours(accessor.getBlock())) return;
            CompoundTag data = accessor.getServerData();
            if (data.contains("Live")) {
                tooltip.add(key("power", onOff(data.getBoolean("Live"))));
            } else if (data.contains("Devices")) {
                tooltip.add(key("devices", data.getInt("Devices")));
            } else {
                BlockState state = accessor.getBlockState();
                if (state.hasProperty(PowerConsumer.OFFLINE) && state.getValue(PowerConsumer.OFFLINE)) {
                    tooltip.add(key("power", onOff(false)));
                }
            }
        }

        @Override
        public ResourceLocation getUid() { return POWER; }
    }

    private enum PowerData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!ours(accessor.getBlock()) || !(accessor.getLevel() instanceof ServerLevel level)) return;
            PowerGrid grid = PowerGrid.get(level);
            BlockPos pos = Links.normalize(level, accessor.getPosition());
            if (grid.breakerOf(pos) != null) data.putBoolean("Live", grid.isLive(pos));
            if (accessor.getBlock() instanceof BreakerBlock) data.putInt("Devices", grid.devicesOf(pos).size());
            if (accessor.getBlockEntity() instanceof CentrifugeBlockEntity centrifuge) data.putInt("Spin", centrifuge.spinLeft());
            if (accessor.getBlockEntity() instanceof GeneratorBlockEntity gen) {
                data.putInt("Fuel", gen.fuelPercent());
                data.putInt("Battery", gen.batteryPercent());
                data.putBoolean("Backup", gen.isBackup());
                data.putBoolean("Broken", gen.isBroken());
            }
        }

        @Override
        public ResourceLocation getUid() { return POWER; }
    }

    // ---- entities --------------------------------------------------------------------------------

    /** Whether a creature sees you as prey (it won't if you've turned into its kind). */
    private enum CreatureInfo implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (!(accessor.getEntity() instanceof LatexBeast beast)) return;
            boolean hostile = LatexBeast.isEnemy(beast, accessor.getPlayer());
            tooltip.add(key(hostile ? "hostile" : "kin").copy().withStyle(hostile ? ChatFormatting.RED : ChatFormatting.GREEN));
        }

        @Override
        public ResourceLocation getUid() { return CREATURES; }
    }

    /** Another player's infection or goo form. */
    private enum PlayerInfo implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("Strain")) return;
            Strain strain = Strain.byId(data.getString("Strain"));
            Strain hybrid = Strain.byId(data.getString("Hybrid"));
            if (data.getBoolean("Transformed")) {
                tooltip.add(key("form", Infection.formName(strain, hybrid)));
            } else if (data.getInt("Progress") > 0) {
                tooltip.add(key("infected", data.getInt("Progress"), Infection.strainName(strain)).copy().withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }

        @Override
        public ResourceLocation getUid() { return INFECTION; }
    }

    private enum InfectionData_ implements IServerDataProvider<EntityAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            if (!(accessor.getEntity() instanceof Player player)) return;
            InfectionData info = Infection.get(player);
            data.putString("Strain", info.strain().id());
            data.putString("Hybrid", info.hybrid().id());
            data.putBoolean("Transformed", info.transformed());
            data.putInt("Progress", info.progress());
        }

        @Override
        public ResourceLocation getUid() { return INFECTION; }
    }
}
