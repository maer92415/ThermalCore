package cofh.thermal.lib.common.block.entity;

import cofh.core.common.block.entity.BlockEntityCoFH;
import cofh.core.common.enchantment.HoldingEnchantment;
import cofh.core.common.item.IAugmentableItem;
import cofh.core.init.CoreDataComponents;
import cofh.core.common.network.packet.client.TileControlPacket;
import cofh.core.common.network.packet.client.TileRedstonePacket;
import cofh.core.common.network.packet.client.TileStatePacket;
import cofh.core.util.control.*;
import cofh.core.util.filter.EmptyFilter;
import cofh.core.util.filter.FilterRegistry;
import cofh.core.util.filter.IFilter;
import cofh.core.util.filter.IFilterable;
import cofh.core.util.helpers.AugmentDataHelper;
import cofh.core.util.helpers.FilterHelper;
import cofh.lib.common.energy.EmptyEnergyStorage;
import cofh.lib.common.energy.EnergyStorageCoFH;
import cofh.lib.common.fluid.FluidStorageCoFH;
import cofh.lib.common.fluid.ManagedTankInv;
import cofh.lib.common.fluid.SimpleTankInv;
import cofh.lib.common.inventory.ItemStorageCoFH;
import cofh.lib.common.inventory.ManagedItemInv;
import cofh.lib.common.inventory.SimpleItemInv;
import cofh.lib.common.xp.EmptyXpStorage;
import cofh.lib.common.xp.XpStorage;
import cofh.lib.util.Utils;
import cofh.lib.util.helpers.LegacyStackDataHelper;
import cofh.lib.util.helpers.MathHelper;
import cofh.lib.util.helpers.SoundHelper;
import cofh.thermal.core.common.config.ThermalClientConfig;
import cofh.thermal.core.common.config.ThermalCoreConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static cofh.core.util.helpers.AugmentableHelper.*;
import static cofh.core.util.helpers.GuiHelper.*;
import static cofh.core.util.helpers.ItemHelper.cloneStack;
import static cofh.core.util.helpers.ItemHelper.consumeItem;
import static cofh.lib.api.StorageGroup.ACCESSIBLE;
import static cofh.lib.api.StorageGroup.INTERNAL;
import static cofh.lib.util.constants.BlockStatePropertiesCoFH.ACTIVE;
import static cofh.lib.util.constants.NBTTags.*;
import static cofh.thermal.core.init.registries.TCoreSounds.SOUND_TINKER;
import static net.minecraft.nbt.Tag.TAG_COMPOUND;

public abstract class AugmentableBlockEntity extends BlockEntityCoFH implements ISecurableTile, IRedstoneControllableTile, MenuProvider, IFilterable {

    protected static final int BASE_ENERGY = 50000;
    protected static final int BASE_PROCESS_TICK = 20;
    protected static final int BASE_XP_STORAGE = 2500;

    protected ManagedItemInv inventory = new ManagedItemInv(this, TAG_ITEM_INV);
    protected ManagedTankInv tankInv = new ManagedTankInv(this, TAG_TANK_INV);
    protected EnergyStorageCoFH energyStorage = EmptyEnergyStorage.INSTANCE;
    protected XpStorage xpStorage = EmptyXpStorage.INSTANCE;
    protected IFilter filter = EmptyFilter.INSTANCE;

    protected SecurityControlModule securityControl = new SecurityControlModule(this);
    protected RedstoneControlModule redstoneControl = new RedstoneControlModule(this);

    protected List<ItemStorageCoFH> augments = Collections.emptyList();
    protected ItemEnchantments enchantments = ItemEnchantments.EMPTY;
    private HolderLookup.Provider serializationProvider;

    public boolean isActive;
    protected FluidStack renderFluid = FluidStack.EMPTY;

    public AugmentableBlockEntity(BlockEntityType<?> tileEntityTypeIn, BlockPos pos, BlockState state) {

        super(tileEntityTypeIn, pos, state);
        redstoneControl.setEnabled(() -> redstoneControlFeature);
    }

    // region BASE PARAMETERS
    protected int getBaseProcessTick() {

        return BASE_PROCESS_TICK;
    }

    protected int getBaseXpStorage() {

        return BASE_XP_STORAGE;
    }
    // endregion

    // region HELPERS
    @Override
    public int invSize() {

        return inventory.getSlots();
    }

    @Override
    public int augSize() {

        return augments.size();
    }

    public SimpleItemInv getItemInv() {

        return inventory;
    }

    public SimpleTankInv getTankInv() {

        return tankInv;
    }

    protected void initHandlers() {

        inventory.initHandlers();
        tankInv.initHandlers();
    }

    @Override
    public void onLoad() {

        super.onLoad();
        updateAugmentState(level.registryAccess());
        updateHandlers();
    }

    protected void updateActiveState(boolean prevActive) {

        if (prevActive != isActive) {
            if (getBlockState().hasProperty(ACTIVE)) {
                level.setBlockAndUpdate(worldPosition, getBlockState().setValue(ACTIVE, isActive));
            }
            TileStatePacket.sendToClient(this);
        }
    }

    protected boolean cacheRenderFluid() {

        return false;
    }

    @Override
    public void neighborChanged(Block blockIn, BlockPos fromPos) {

        if (level != null && redstoneControl.isControllable()) {
            redstoneControl.setPower(level.getBestNeighborSignal(worldPosition));
            TileRedstonePacket.sendToClient(this);
        }
    }

    @Override
    public void onPlacedBy(Level worldIn, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {

        super.onPlacedBy(worldIn, pos, state, placer, stack);

        ItemEnchantments placedEnchantments = stack.get(DataComponents.ENCHANTMENTS);
        if (placedEnchantments != null) {
            enchantments = placedEnchantments;
        }

        updateAugmentState();

        if (redstoneControl.isControllable()) {
            redstoneControl.setPower(worldIn.getBestNeighborSignal(worldPosition));
        }
        onControlUpdate();
    }

    @Override
    public void onReplaced(BlockState state, Level worldIn, BlockPos pos, BlockState newState) {

        if (!keepItems()) {
            for (int i = 0; i < invSize() - augSize(); ++i) {
                Utils.dropItemStackIntoWorldWithRandomness(inventory.getStackInSlot(i), worldIn, pos);
            }
        }
        if (!ThermalCoreConfig.keepAugments.get()) {
            for (int i = invSize() - augSize(); i < invSize(); ++i) {
                Utils.dropItemStackIntoWorldWithRandomness(inventory.getStackInSlot(i), worldIn, pos);
            }
        }
        if (xpStorage.getStored() > 0) {
            spawnXpOrbs(level, xpStorage.getStored(), Vec3.atBottomCenterOf(pos));
        }
    }

    @Override
    public ItemStack createItemStackTag(ItemStack stack) {

        HolderLookup.Provider registries = level.registryAccess();
        if (ThermalCoreConfig.keepAugments.get() && augSize() > 0 && stack.getItem() instanceof IAugmentableItem augmentableItem) {
            augmentableItem.setAugments(stack, getAugmentsAsList());
        }
        CompoundTag nbt = stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
        if (keepEnergy()) {
            getEnergyStorage().writeWithParams(nbt);
        }
        if (keepItems()) {
            getItemInv().writeSlotsToNBT(registries, nbt, 0, invSize() - augSize());
        }
        if (ThermalCoreConfig.keepAugments.get() && augSize() > 0) {
            getItemInv().writeSlotsToNBTUnordered(registries, nbt, TAG_AUGMENTS, invSize() - augSize());
            filter.write(registries, nbt);
        }
        if (keepFluids()) {
            getTankInv().write(registries, nbt);
        }
        // TODO: Keep XP?

        if (ThermalCoreConfig.keepRSControl.get() && redstoneControlFeature) {
            redstoneControl().writeSettings(nbt);
        }
        if (ThermalCoreConfig.keepSideConfig.get() && this instanceof IReconfigurableTile) {
            ((IReconfigurableTile) this).reconfigControl().writeSettings(nbt);
        }
        if (ThermalCoreConfig.keepTransferControl.get() && this instanceof ITransferControllableTile) {
            ((ITransferControllableTile) this).transferControl().writeSettings(nbt);
        }
        if (hasSecurity()) {
            securityControl().write(nbt);
        }
        if (!nbt.isEmpty()) {
            BlockItem.setBlockEntityData(stack, getType(), nbt);
        }
        if (!enchantments.isEmpty()) {
            stack.set(DataComponents.ENCHANTMENTS, enchantments);
        }
        applyRetainedComponents(stack);
        return super.createItemStackTag(stack);
    }

    @Override
    public boolean onActivatedDelegate(Level world, BlockPos pos, BlockState state, Player player, InteractionHand hand, BlockHitResult result) {

        if (player.isSecondaryUseActive()) {
            return openFilterGui((ServerPlayer) player);
        }
        ItemStack stack = player.getItemInHand(hand);
        if (augValidator().test(stack)) {
            if (attemptAugmentInstall(stack)) {
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, consumeItem(stack, 1));
                }
                player.level().playSound(null, player.blockPosition(), SOUND_TINKER.value(), SoundSource.PLAYERS, 0.1F, (MathHelper.RANDOM.nextFloat() - MathHelper.RANDOM.nextFloat()) * 0.35F + 0.9F);
                player.level().sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            } else {
                player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.1F, 0.25F);
            }
            return true;
        }
        return super.onActivatedDelegate(world, pos, state, player, hand, result);
    }

    public void markChunkUnsaved() {

        if (this.level != null) {
            if (this.level.hasChunkAt(this.worldPosition)) {
                this.level.getChunkAt(this.worldPosition).setUnsaved(true);
            }
        }
    }

    protected boolean keepEnergy() {

        return ThermalCoreConfig.keepEnergy.get();
    }

    protected boolean keepFluids() {

        return ThermalCoreConfig.keepFluids.get();
    }

    protected boolean keepItems() {

        return ThermalCoreConfig.keepItems.get();
    }
    // endregion

    // region DATA COMPONENTS
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {

        super.collectImplicitComponents(components);
        if (!enchantments.isEmpty()) {
            components.set(DataComponents.ENCHANTMENTS, enchantments);
        }
        if (keepEnergy() && energyStorage.getEnergyStored() > 0) {
            components.set(CoreDataComponents.ENERGY, energyStorage.getEnergyStored());
        }
        if (keepItems()) {
            ItemContainerContents contents = retainedItemContents();
            if (contents != ItemContainerContents.EMPTY) {
                components.set(CoreDataComponents.ITEM_STORAGE, contents);
            }
        }
        if (ThermalCoreConfig.keepAugments.get() && augSize() > 0) {
            ItemContainerContents contents = ItemContainerContents.fromItems(getAugmentsAsList());
            if (contents != ItemContainerContents.EMPTY) {
                components.set(CoreDataComponents.AUGMENTS, contents);
            }
        }
        if (keepFluids() && tankInv.getTanks() == 1 && !tankInv.get(0).isEmpty()) {
            components.set(CoreDataComponents.FLUID_STORAGE, SimpleFluidContent.copyOf(tankInv.get(0)));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {

        super.applyImplicitComponents(input);

        ItemEnchantments storedEnchantments = input.get(DataComponents.ENCHANTMENTS);
        if (storedEnchantments != null) {
            enchantments = storedEnchantments;
        }
        ItemContainerContents storedAugments = input.get(CoreDataComponents.AUGMENTS);
        if (storedAugments != null) {
            int firstAugment = invSize() - augSize();
            for (int i = 0; i < augSize(); ++i) {
                inventory.set(firstAugment + i, i < storedAugments.getSlots() ? storedAugments.getStackInSlot(i).copy() : ItemStack.EMPTY);
            }
        }
        // Capacities and validators must reflect retained augments before any
        // retained energy, fluid, or item contents are applied.
        if (level != null) {
            updateAugmentState(level.registryAccess());
        }
        Integer storedEnergy = input.get(CoreDataComponents.ENERGY);
        if (storedEnergy != null) {
            energyStorage.setEnergyStored(storedEnergy);
        }
        ItemContainerContents storedItems = input.get(CoreDataComponents.ITEM_STORAGE);
        if (storedItems != null) {
            int itemSlots = invSize() - augSize();
            for (int i = 0; i < itemSlots; ++i) {
                inventory.set(i, i < storedItems.getSlots() ? storedItems.getStackInSlot(i).copy() : ItemStack.EMPTY);
            }
        }
        SimpleFluidContent storedFluid = input.get(CoreDataComponents.FLUID_STORAGE);
        if (storedFluid != null && tankInv.getTanks() == 1) {
            tankInv.set(0, storedFluid.copy());
        }
    }

    private void applyRetainedComponents(ItemStack stack) {

        if (!enchantments.isEmpty()) {
            stack.set(DataComponents.ENCHANTMENTS, enchantments);
        }
        if (keepEnergy() && energyStorage.getEnergyStored() > 0) {
            stack.set(CoreDataComponents.ENERGY, energyStorage.getEnergyStored());
        }
        if (keepItems()) {
            ItemContainerContents contents = retainedItemContents();
            if (contents != ItemContainerContents.EMPTY) {
                stack.set(CoreDataComponents.ITEM_STORAGE, contents);
            }
        }
        if (ThermalCoreConfig.keepAugments.get() && augSize() > 0) {
            ItemContainerContents contents = ItemContainerContents.fromItems(getAugmentsAsList());
            if (contents != ItemContainerContents.EMPTY) {
                stack.set(CoreDataComponents.AUGMENTS, contents);
            }
        }
        if (keepFluids() && tankInv.getTanks() == 1 && !tankInv.get(0).isEmpty()) {
            stack.set(CoreDataComponents.FLUID_STORAGE, SimpleFluidContent.copyOf(tankInv.get(0)));
        }
    }

    private ItemContainerContents retainedItemContents() {

        int itemSlots = invSize() - augSize();
        if (itemSlots <= 0) {
            return ItemContainerContents.EMPTY;
        }
        List<ItemStack> items = new ArrayList<>(itemSlots);
        for (int i = 0; i < itemSlots; ++i) {
            ItemStack item = inventory.get(i);
            if (item.getCount() > 99) {
                // ItemContainerContents cannot encode CoFH's extended IntCount stacks.
                return ItemContainerContents.EMPTY;
            }
            items.add(item.copy());
        }
        return ItemContainerContents.fromItems(items);
    }
    // endregion

    // region GUI
    public ItemStorageCoFH getSlot(int slot) {

        return inventory.getSlot(slot);
    }

    public FluidStorageCoFH getTank(int tank) {

        return tankInv.getTank(tank);
    }

    public EnergyStorageCoFH getEnergyStorage() {

        return energyStorage;
    }

    public FluidStack getRenderFluid() {

        return renderFluid;
    }

    public int getScaledDuration() {

        return getScaledDuration(DURATION);
    }

    public int getScaledDuration(int scale) {

        return isActive ? scale : 0;
    }

    public int getScaledProgress() {

        return getScaledProgress(PROGRESS);
    }

    public int getScaledProgress(int scale) {

        return isActive ? scale : 0;
    }

    public int getScaledSpeed() {

        return getScaledSpeed(SPEED);
    }

    public int getScaledSpeed(int scale) {

        return isActive ? scale : 0;
    }

    public int getCurSpeed() {

        return -1;
    }

    public int getMaxSpeed() {

        return -1;
    }

    public double getEfficiency() {

        return -1.0D;
    }

    @Override
    public boolean clearEnergy(int coil) {

        return energyStorage.clear();
    }

    @Override
    public boolean clearSlot(int slot) {

        if (slot >= inventory.getSlots()) {
            return false;
        }
        if (inventory.getSlot(slot).clear()) {
            onInventoryChanged(slot);
            return true;
        }
        return false;
    }

    @Override
    public boolean clearTank(int tank) {

        if (tank >= tankInv.getTanks()) {
            return false;
        }
        if (tankInv.getTank(tank).clear()) {
            onTankChanged(tank);
            return true;
        }
        return false;
    }
    // endregion

    // region NETWORK

    // CONTROL
    @Override
    public FriendlyByteBuf getControlPacket(FriendlyByteBuf buffer) {

        super.getControlPacket(buffer);

        securityControl.writeToBuffer(buffer);
        redstoneControl.writeToBuffer(buffer);

        writeFluidStack(buffer, renderFluid);

        return buffer;
    }

    @Override
    public void handleControlPacket(FriendlyByteBuf buffer) {

        super.handleControlPacket(buffer);

        securityControl.readFromBuffer(buffer);
        redstoneControl.readFromBuffer(buffer);

        renderFluid = readFluidStack(buffer);
    }

    // GUI
    @Override
    public FriendlyByteBuf getGuiPacket(FriendlyByteBuf buffer) {

        super.getGuiPacket(buffer);

        buffer.writeBoolean(isActive);
        writeFluidStack(buffer, renderFluid);

        energyStorage.writeToBuffer(buffer);
        xpStorage.writeToBuffer(buffer);

        for (int i = 0; i < tankInv.getTanks(); ++i) {
            writeFluidStack(buffer, tankInv.get(i));
        }
        return buffer;
    }

    @Override
    public void handleGuiPacket(FriendlyByteBuf buffer) {

        super.handleGuiPacket(buffer);

        isActive = buffer.readBoolean();
        renderFluid = readFluidStack(buffer);

        energyStorage.readFromBuffer(buffer);
        xpStorage.readFromBuffer(buffer);

        for (int i = 0; i < tankInv.getTanks(); ++i) {
            tankInv.set(i, readFluidStack(buffer));
        }
    }

    // REDSTONE
    @Override
    public FriendlyByteBuf getRedstonePacket(FriendlyByteBuf buffer) {

        super.getRedstonePacket(buffer);

        buffer.writeInt(redstoneControl.getPower());

        return buffer;
    }

    @Override
    public void handleRedstonePacket(FriendlyByteBuf buffer) {

        super.handleRedstonePacket(buffer);

        redstoneControl.setPower(buffer.readInt());
    }

    // STATE
    @Override
    public FriendlyByteBuf getStatePacket(FriendlyByteBuf buffer) {

        super.getStatePacket(buffer);

        buffer.writeBoolean(isActive);
        writeFluidStack(buffer, renderFluid);

        return buffer;
    }

    @Override
    public void handleStatePacket(FriendlyByteBuf buffer) {

        super.handleStatePacket(buffer);

        boolean prevActive = isActive;

        isActive = buffer.readBoolean();
        renderFluid = readFluidStack(buffer);

        if (ThermalClientConfig.blockAmbientSounds.get() && isActive && !prevActive) {
            SoundHelper.playSound(getSound());
        }
    }

    private void writeFluidStack(FriendlyByteBuf buffer, FluidStack fluid) {

        buffer.writeNbt((CompoundTag) fluid.saveOptional(level.registryAccess()));
    }

    private FluidStack readFluidStack(FriendlyByteBuf buffer) {

        CompoundTag tag = buffer.readNbt();
        return tag == null ? FluidStack.EMPTY : FluidStack.parseOptional(level.registryAccess(), tag);
    }
    // endregion

    // region NBT
    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {

        super.loadAdditional(nbt, registries);

        CompoundTag data = nbt.copy();
        migrateLegacyStacks(data, registries);

        isActive = data.getBoolean(TAG_ACTIVE);

        enchantments = deserializeEnchantments(data.getList(TAG_ENCHANTMENTS, TAG_COMPOUND), registries);

        inventory.read(registries, data);

        if (data.contains(TAG_AUGMENTS)) {
            inventory.readSlotsUnordered(registries, data.getList(TAG_AUGMENTS, TAG_COMPOUND), invSize() - augSize());
        }
        updateAugmentState(registries);

        tankInv.read(registries, data);
        energyStorage.read(data);
        xpStorage.read(data);
        filter.read(registries, data);

        securityControl.read(data);
        redstoneControl.read(data);

        renderFluid = FluidStack.parseOptional(registries, data.getCompound(TAG_RENDER_FLUID));
    }

    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {

        super.saveAdditional(nbt, registries);

        nbt.putBoolean(TAG_ACTIVE, isActive);

        nbt.put(TAG_ENCHANTMENTS, serializeEnchantments(enchantments));

        inventory.write(registries, nbt);
        tankInv.write(registries, nbt);
        getEnergyStorage().write(nbt);
        getXpStorage().write(nbt);
        filter.write(registries, nbt);

        securityControl.write(nbt);
        redstoneControl.write(nbt);

        if (!renderFluid.isEmpty()) {
            nbt.put(TAG_RENDER_FLUID, renderFluid.save(registries));
        }
    }

    private static ListTag serializeEnchantments(ItemEnchantments enchantments) {

        ListTag tags = new ListTag();
        for (var entry : enchantments.entrySet()) {
            entry.getKey().unwrapKey().ifPresent(key -> {
                CompoundTag tag = new CompoundTag();
                tag.putString("id", key.location().toString());
                tag.putShort("lvl", (short) entry.getIntValue());
                tags.add(tag);
            });
        }
        return tags;
    }

    private static ItemEnchantments deserializeEnchantments(ListTag tags, HolderLookup.Provider registries) {

        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        HolderLookup.RegistryLookup<Enchantment> lookup = registries.lookupOrThrow(Registries.ENCHANTMENT);
        for (int i = 0; i < tags.size(); ++i) {
            CompoundTag tag = tags.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
            if (id == null) {
                continue;
            }
            lookup.get(ResourceKey.create(Registries.ENCHANTMENT, id)).ifPresent(holder ->
                    enchantments.set(holder, Mth.clamp(tag.getInt("lvl"), 0, 255)));
        }
        return enchantments.toImmutable();
    }

    private static void migrateLegacyStacks(Tag value, HolderLookup.Provider registries) {

        if (value instanceof CompoundTag compound) {
            for (String key : new ArrayList<>(compound.getAllKeys())) {
                Tag child = compound.get(key);
                if (child != null) {
                    migrateLegacyStacks(child, registries);
                }
            }
            migrateLegacyItemStack(compound, registries);
            migrateLegacyFluidStack(compound, registries);
        } else if (value instanceof ListTag list) {
            for (int i = 0; i < list.size(); ++i) {
                migrateLegacyStacks(list.get(i), registries);
            }
        }
    }

    private static void migrateLegacyItemStack(CompoundTag tag, HolderLookup.Provider registries) {

        if (!tag.contains("id", Tag.TAG_STRING) || !tag.contains("Count", Tag.TAG_ANY_NUMERIC)) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
        if (id == null) {
            return;
        }
        BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> {
            int count = tag.getByte("Count") & 255;
            ItemStack stack = new ItemStack(item, count);
            if (stack.isEmpty()) {
                return;
            }
            if (tag.contains("tag", Tag.TAG_COMPOUND)) {
                LegacyStackDataHelper.applyLegacyTag(stack, tag.getCompound("tag"));
            }
            tag.merge((CompoundTag) stack.save(registries, new CompoundTag()));
        });
    }

    private static void migrateLegacyFluidStack(CompoundTag tag, HolderLookup.Provider registries) {

        if (!tag.contains(TAG_FLUID_NAME, Tag.TAG_STRING) || !tag.contains(TAG_AMOUNT, Tag.TAG_ANY_NUMERIC)) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(tag.getString(TAG_FLUID_NAME));
        if (id == null) {
            return;
        }
        BuiltInRegistries.FLUID.getOptional(id).ifPresent(fluid -> {
            FluidStack stack = new FluidStack(fluid, tag.getInt(TAG_AMOUNT));
            if (stack.isEmpty()) {
                return;
            }
            if (tag.contains("Tag", Tag.TAG_COMPOUND)) {
                LegacyStackDataHelper.applyLegacyTag(stack, tag.getCompound("Tag"));
            }
            tag.merge((CompoundTag) stack.save(registries, new CompoundTag()));
        });
    }
    // endregion

    // region AUGMENTS
    protected boolean redstoneControlFeature = defaultRedstoneControlState();
    protected boolean xpStorageFeature = defaultXpStorageState();

    protected boolean creativeEnergy = false;
    protected boolean creativeTanks = false;
    // protected boolean creativeSlots = false;

    // This is CLEARED after augments are finalized.
    protected CompoundTag augmentNBT;

    protected final boolean attemptAugmentInstall(ItemStack stack) {

        for (ItemStorageCoFH augSlot : augments) {
            if (augSlot.isEmpty() && augSlot.isItemValid(stack)) {
                augSlot.setItemStack(cloneStack(stack, 1));
                updateAugmentState();
                return true;
            }
        }
        return false;
    }

    /**
     * This should be called AFTER all other slots have been added.
     * Augment slots are added to the INTERNAL inventory category.
     *
     * @param numAugments Number of augment slots to add.
     */
    protected final void addAugmentSlots(int numAugments) {

        augments = new ArrayList<>(numAugments);
        for (int i = 0; i < numAugments; ++i) {
            ItemStorageCoFH slot = new ItemStorageCoFH(1, augValidator());
            augments.add(slot);
            inventory.addSlot(slot, INTERNAL);
        }
        ((ArrayList<ItemStorageCoFH>) augments).trimToSize();
    }

    protected final void updateAugmentState() {

        if (level != null) {
            updateAugmentState(level.registryAccess());
        }
    }

    private void updateAugmentState(HolderLookup.Provider registries) {

        serializationProvider = registries;
        try {
            resetAttributes();
            for (ItemStorageCoFH slot : augments) {
                ItemStack augment = slot.getItemStack();
                CompoundTag augmentData = AugmentDataHelper.getAugmentData(augment);
                if (augmentData == null) {
                    continue;
                }
                setAttributesFromAugment(augmentData);
            }
            finalizeAttributes(enchantments);
        } finally {
            augmentNBT = null;
            serializationProvider = null;
        }
    }

    protected final List<ItemStack> getAugmentsAsList() {

        return augments.stream().map(ItemStorageCoFH::getItemStack).collect(Collectors.toList());
    }

    protected Predicate<ItemStack> augValidator() {

        return AugmentDataHelper::hasAugmentData;
    }

    protected void resetAttributes() {

        augmentNBT = new CompoundTag();

        redstoneControlFeature = defaultRedstoneControlState();
        xpStorageFeature = defaultXpStorageState();

        creativeEnergy = false;
        creativeTanks = false;
        // creativeSlots = false;
    }

    protected void setAttributesFromAugment(CompoundTag augmentData) {

        redstoneControlFeature |= getAttributeMod(augmentData, TAG_AUGMENT_FEATURE_RS_CONTROL) > 0;
        xpStorageFeature |= getAttributeMod(augmentData, TAG_AUGMENT_FEATURE_XP_STORAGE) > 0;

        setAttributeFromAugmentMax(augmentNBT, augmentData, TAG_AUGMENT_BASE_MOD);
        setAttributeFromAugmentMax(augmentNBT, augmentData, TAG_AUGMENT_RF_XFER);
        setAttributeFromAugmentMax(augmentNBT, augmentData, TAG_AUGMENT_RF_STORAGE);
        setAttributeFromAugmentMax(augmentNBT, augmentData, TAG_AUGMENT_FLUID_STORAGE);
        setAttributeFromAugmentMax(augmentNBT, augmentData, TAG_AUGMENT_ITEM_STORAGE);

        setAttributeFromAugmentString(augmentNBT, augmentData, TAG_FILTER_TYPE);

        creativeEnergy |= getAttributeMod(augmentData, TAG_AUGMENT_RF_CREATIVE) > 0;
        creativeTanks |= getAttributeMod(augmentData, TAG_AUGMENT_FLUID_CREATIVE) > 0;
        // creativeSlots |= getAttributeMod(augmentData, TAG_AUGMENT_ITEM_CREATIVE) > 0;
    }

    protected void finalizeAttributes(ItemEnchantments enchantments) {

        float holdingMod = getHoldingMod(enchantments);
        float baseMod = getAttributeModWithDefault(augmentNBT, TAG_AUGMENT_BASE_MOD, 1.0F);

        float energyStorageMod = holdingMod * baseMod * getAttributeModWithDefault(augmentNBT, TAG_AUGMENT_RF_STORAGE, 1.0F);
        float fluidStorageMod = holdingMod * baseMod * getAttributeModWithDefault(augmentNBT, TAG_AUGMENT_FLUID_STORAGE, 1.0F);
        float itemStorageMod = holdingMod * baseMod * getAttributeModWithDefault(augmentNBT, TAG_AUGMENT_ITEM_STORAGE, 1.0F);
        float xpStorageMod = holdingMod * baseMod;

        float energyXferMod = baseMod * getAttributeModWithDefault(augmentNBT, TAG_AUGMENT_RF_XFER, 1.0F);

        energyStorage.applyModifiers(energyStorageMod, energyXferMod).setCreative(() -> creativeEnergy);

        for (int i = 0; i < tankInv.getTanks(); ++i) {
            tankInv.getTank(i).applyModifiers(fluidStorageMod).setCreative(() -> creativeTanks);
        }
        //        for (int i = 0; i < inventory.getSlots(); ++i) {
        //            inventory.getSlot(i).applyModifiers(itemStorageMod).setCreative(() -> creativeSlots);
        //        }

        // TODO: XP Storage improvement
        int storedXp = xpStorage.getStored();
        xpStorage.applyModifiers(xpStorageMod * (xpStorageFeature ? 1 : 0));
        if (storedXp > 0 && xpStorage.getStored() < storedXp) {
            spawnXpOrbs(level, storedXp - xpStorage.getStored(), Vec3.atBottomCenterOf(worldPosition));
        }

        HolderLookup.Provider registries = serializationProvider != null ? serializationProvider : level.registryAccess();
        CompoundTag filterNBT = filter.write(registries, new CompoundTag());
        filter = level == null
                ? FilterRegistry.getFilter(getAttributeModString(augmentNBT, TAG_FILTER_TYPE), filterNBT, registries)
                : FilterRegistry.getFilter(getAttributeModString(augmentNBT, TAG_FILTER_TYPE), filterNBT, this);
    }

    protected boolean defaultReconfigState() {

        return ThermalCoreConfig.defaultReconfigSides.get();
    }

    protected boolean defaultRedstoneControlState() {

        return ThermalCoreConfig.defaultRSControl.get();
    }

    protected boolean defaultXpStorageState() {

        return ThermalCoreConfig.defaultXPStorage.get();
    }

    protected float getHoldingMod(ItemEnchantments enchantments) {

        int holding = HoldingEnchantment.getLevel(enchantments);
        return 1 + holding / 2F;
    }
    // endregion

    // region MODULES
    @Override
    public SecurityControlModule securityControl() {

        return securityControl;
    }

    @Override
    public RedstoneControlModule redstoneControl() {

        return redstoneControl;
    }
    // endregion

    // region CAPABILITIES
    protected IEnergyStorage energyCap = null;
    protected IItemHandler itemCap = null;
    protected IFluidHandler fluidCap = null;

    protected void updateHandlers() {

        energyCap = energyStorage.getCapacity() > 0 ? energyStorage : null;
        itemCap = inventory.hasAccessibleSlots() ? inventory.getHandler(ACCESSIBLE) : null;
        fluidCap = tankInv.hasAccessibleTanks() ? tankInv.getHandler(ACCESSIBLE) : null;

        if (level != null) {
            level.invalidateCapabilities(worldPosition);
        }
    }

    public IEnergyStorage getEnergyCapability(@Nullable Direction side) {

        if (energyCap == null && energyStorage.getCapacity() > 0) {
            energyCap = energyStorage;
        }
        return energyCap;
    }

    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {

        if (itemCap == null && inventory.hasAccessibleSlots()) {
            itemCap = inventory.getHandler(ACCESSIBLE);
        }
        return itemCap;
    }

    public IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {

        if (fluidCap == null && tankInv.hasAccessibleTanks()) {
            fluidCap = tankInv.getHandler(ACCESSIBLE);
        }
        return fluidCap;
    }
    // endregion

    // region IFilterable
    @Override
    public IFilter getFilter() {

        return filter;
    }

    @Override
    public void onFilterChanged() {

    }

    @Override
    public boolean hasGui() {

        return canOpenGui();
    }

    @Override
    public boolean openGui(ServerPlayer player) {

        if (canOpenGui()) {
            player.openMenu(this, worldPosition);
            return true;
        }
        return false;
    }

    @Override
    public boolean openFilterGui(ServerPlayer player) {

        if (filter instanceof MenuProvider provider) {
            FilterHelper.openTileScreen(player, provider, worldPosition);
            return true;
        }
        return false;
    }
    // endregion

    // region MenuProvider
    @Override
    public Component getDisplayName() {

        return Component.translatable(this.getBlockState().getBlock().getDescriptionId());
    }
    // endregion

    // region ITileCallback
    @Override
    public void onInventoryChanged(int slot) {

        /* Implicit requirement here that augments always come LAST in slot order.
        This isn't a bad assumption/rule though, as it's a solid way to handle it.*/
        if (slot >= invSize() - augSize()) {
            updateAugmentState();
        }
        markChunkUnsaved();
    }

    //    @Override
    //    public void onTankChanged(int tank) {
    //
    //        markChunkUnsaved();
    //    }

    @Override
    public void onControlUpdate() {

        updateHandlers();
        callNeighborStateChange();
        TileControlPacket.sendToClient(this);
        markChunkUnsaved();
    }
    // endregion

    // region ITileXpHandler
    @Override
    public XpStorage getXpStorage() {

        return xpStorage;
    }
    // endregion

    // region IConveyableData
    @Override
    public void readConveyableData(Player player, CompoundTag tag) {

        redstoneControl.readSettings(tag);

        onControlUpdate();
    }

    @Override
    public void writeConveyableData(Player player, CompoundTag tag) {

        redstoneControl.writeSettings(tag);
    }
    // endregion
}
