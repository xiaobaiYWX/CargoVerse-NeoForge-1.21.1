package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes;
import cn.or15.cargoverse.manufacturing.builder.*;
import cn.or15.cargoverse.menu.*;
import cn.or15.cargoverse.registry.*;
import cn.or15.cargoverse.ship.*;
import cn.or15.cargoverse.trade.*;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

import java.util.*;

/**
 * Only the global cargo ledger owns work-in-progress materials; this BE holds ordinary input slots.
 */
public final class CargoBuilderBlockEntity extends BlockEntity
        implements MenuProvider, cn.or15.cargoverse.worldui.WorldUiController {
    public static final int MAX_OUTPUT_WAIT_TICKS = 3 * 60 * 20;
    public final SimpleContainer inputs =
            new SimpleContainer(1) {
                @Override
                public void setChanged() {
                    super.setChanged();
                    CargoBuilderBlockEntity.this.setChanged();
                }
            };
    private UUID owner = new UUID(0, 0);
    private long jobId;
    private ItemStack syncedBlueprint = ItemStack.EMPTY;
    public int progress, duration;
    public String status = "idle", name = "";
    public CargoStructurePreviewSnapshot preview = CargoStructurePreviewSnapshot.EMPTY;
    public BlockPos outputOrigin = BlockPos.ZERO;
    public int rotation;
    private StructureTemplate frozen;
    private boolean reconciled;
    private CargoManufacturingRecipes.Recipe cachedRecipe;
    private boolean missingMaterials;
    public java.util.List<String> materialLines = java.util.List.of();

    public CargoBuilderBlockEntity(BlockPos p, BlockState s) {
        super(ModBlockEntities.CARGO_BUILDER.get(), p, s);
    }

    public void setOwner(UUID id) {
        owner = id;
        setChanged();
    }

    public boolean access(Player p) {
        return p.mayBuild()
                && !p.isSpectator()
                && (owner.equals(new UUID(0, 0))
                        || owner.equals(p.getUUID())
                        || p.hasPermissions(2));
    }

    /** Only world interaction may transfer the physical blueprint. */
    public boolean transferBlueprint(ServerPlayer player, InteractionHand hand) {
        if (!(level instanceof ServerLevel server) || player.level()!=level
            || player.distanceToSqr(worldPosition.getCenter())>64 || !access(player)
            || !isWorldUiStructureValid()) return false;
        reconcile();
        if (busy()) return false;
        var held=player.getItemInHand(hand);
        if (held.isEmpty()) {
            if (inputs.getItem(0).isEmpty()) return false;
            var taken=inputs.removeItem(0,1);
            if (!player.getInventory().add(taken)) player.drop(taken,false);
        } else {
            if (!held.is(ModItems.CARGO_BLUEPRINT.get()) || !inputs.getItem(0).isEmpty()) return false;
            inputs.setItem(0,held.split(1));
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        idlePreview(server);
        updated();
        return true;
    }

    /** Display the escrowed blueprint while work is active, without exposing its real slot. */
    public ItemStack displayedBlueprint() {
        if (level != null && level.isClientSide) return syncedBlueprint.copy();
        if (busy() && level instanceof ServerLevel) {
            var task=job();
            if (task!=null) return ItemStack.parseOptional(level.registryAccess(),task.getCompound("Blueprint"));
        }
        return inputs.getItem(0).copy();
    }

    public boolean busy() {
        return jobId > 0;
    }

    /** Read-only identity for client visual transitions; never resolves the server ledger. */
    public long visualJobId() {
        return jobId;
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return level != null
                && cn.or15.cargoverse.block.CargoBuilderBlock.isComplete(
                        level, worldPosition, getBlockState());
    }

    @Override
    public boolean isWorldUiInteractionAllowed(ServerPlayer player) {
        return access(player);
    }

    @Override
    public cn.or15.cargoverse.worldui.WorldUiTargetSnapshot worldUiTargetSnapshot() {
        return cn.or15.cargoverse.worldui.WorldUiTargetCache.snapshot(
                this,
                cn.or15.cargoverse.worldui.terminal.CargoBuilderWorldUi.ID,
                0,
                0,
                () ->
                        cn.or15.cargoverse.worldui.terminal.CargoBuilderSurfaces.create(
                                worldPosition,
                                getBlockState()
                                        .getValue(
                                                cn.or15.cargoverse.block.CargoBuilderBlock
                                                        .FACING)));
    }

    public boolean openMenu(ServerPlayer player) {
        if (player.level() != level
                || player.distanceToSqr(worldPosition.getCenter()) > 64
                || !access(player)
                || !isWorldUiStructureValid()) return false;
        player.openMenu(this, worldPosition);
        return true;
    }

    public boolean missingMaterials() {
        return !busy() && missingMaterials;
    }

    public boolean printing() {
        return busy() && "printing".equals(status) && progress < duration;
    }

    public boolean areaObstructed() {
        return "spawn_area_blocked".equals(status)
                || "spawn_area_physics_structure".equals(status)
                || "reserved".equals(status);
    }

    private CargoInstanceRepository repository() {
        return CargoInstanceRepository.get((ServerLevel) level);
    }

    public CompoundTag job() {
        return jobId == 0 ? null : repository().builderJob(jobId);
    }

    private void reconcile() {
        if (reconciled) return;
        reconciled = true;
        if (jobId == 0)
            for (var j : repository().builderJobs())
                if (j.getString("Dimension").equals(level.dimension().location().toString())
                        && BlockPos.of(j.getLong("Machine")).equals(worldPosition)) {
                    jobId = j.getLong("Id");
                    break;
                }
    }

    public boolean start(ServerPlayer player) {
        reconcile();
        if (player.level() != level
                || player.distanceToSqr(worldPosition.getCenter()) > 64
                || !access(player)
                || busy()
                || !isWorldUiStructureValid()) return false;
        if (!cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess.isStatic(
                level, worldPosition)) return reject("static");
        var recipe =
                CargoManufacturingRecipes.INSTANCE.get(CargoBlueprints.recipe(inputs.getItem(0)));
        if (recipe == null || inputs.getItem(0).getCount() != 1) return reject("blueprint");
        var offer = CargoContainerOfferService.resolve(recipe.container().toString()).orElse(null);
        if (offer == null) return reject("recipe");
        var server = (ServerLevel) level;
        if (!cn.or15.cargoverse.player.PlayerShippingProfileSavedData.get(server)
                .isRegistered(player.getUUID())) {
            return rejectPlayer(player,"license","message.cargoverse.builder.registration_required");
        }
        String license = CargoShippingLicense.progress(CargoShippingLicenseSavedData.get(server)
            .getExperience(player.getUUID())).currentLevel();
        String required = !CargoShippingLicense.canPurchase(license,offer.cargoLevel())
            ? offer.cargoLevel() : recipe.license();
        if (!CargoShippingLicense.canPurchase(license,required)) {
            return rejectPlayer(player,"license","message.cargoverse.builder.license_required",required,license);
        }
        var usage = CargoInstanceRepository.get(server).dispatchPointUsage(player.getUUID(),license);
        if (offer.container().isStarter() && CargoInstanceRepository.get(server).ownsStarterContainer(player.getUUID()))
            return rejectPlayer(player,"starter_owned","message.cargoverse.builder.starter_owned");
        if (!offer.container().isStarter() && !usage.canAcquire(offer.container().dispatchPoints())) {
            return rejectPlayer(player,"dispatch","message.cargoverse.builder.dispatch_required",
                usage.available(),offer.container().dispatchPoints(),usage.occupied(),usage.budget());
        }
        var template = server.getStructureManager().get(offer.container().template()).orElse(null);
        if (template == null) return reject("template");
        Rotation turn =
                turn(getBlockState().getValue(cn.or15.cargoverse.block.CargoBuilderBlock.FACING));
        var size = template.getSize(turn);
        if ((long) size.getX() * size.getY() * size.getZ() > 32768) return reject("template");
        var facing = getBlockState().getValue(cn.or15.cargoverse.block.CargoBuilderBlock.FACING);
        var center = outputCenter(facing, size);
        var volume = CargoSpawnAreaValidator.templateVolume(center, size);
        var area = CargoSpawnAreaValidator.validate(server, volume.origin(), size);
        if (!area.clear()) return reject(area.failureCode());
        var box =
                new AABB(
                        net.minecraft.world.phys.Vec3.atLowerCornerOf(volume.origin()),
                        net.minecraft.world.phys.Vec3.atLowerCornerOf(
                                volume.end().offset(1, 1, 1)));
        for (var j : repository().builderJobs())
            if (j.getString("Dimension").equals(level.dimension().location().toString())
                    && box.intersects(bounds(j))) return reject("reserved");
        var materialSource = CargoBuilderMaterials.source(this);
        var plan = CargoBuilderMaterials.assess(this);
        if (!plan.sufficient()) return reject("materials");
        var repo = CargoInstanceRepository.get(server);
        long id = repo.allocateId();
        var stats = offer.stats();
        var def = offer.container();
        var equipment =
                new CargoContainerSnapshot(
                        def.displayName(),
                        def.description(),
                        def.template().toString(),
                        def.manufacturer().toString(),
                        def.sizeClass().name(),
                        def.dispatchPoints(),
                        stats.capacity(),
                        stats.emptyMass(),
                        offer.allowedCargoClasses(),
                        offer.capacityProfiles(),
                        "",
                        0);
        var asset =
                new CargoContainerInstance(
                        id,
                        player.getUUID(),
                        UUID.randomUUID().toString(),
                        def.id().toString(),
                        equipment,
                        CargoLoad.EMPTY,
                        null,
                        "building",
                        "",
                        level.getGameTime(),
                        0,
                        worldPosition,
                        def.isStarter());
        var j = new CompoundTag();
        j.putLong("Id", id);
        j.putUUID("Owner", player.getUUID());
        j.putString("Dimension", level.dimension().location().toString());
        j.putLong("Machine", worldPosition.asLong());
        j.putLong("Center", center.asLong());
        j.putLong("Origin", volume.origin().asLong());
        j.putInt("X", size.getX());
        j.putInt("Y", size.getY());
        j.putInt("Z", size.getZ());
        j.putInt("Rotation", turn.ordinal());
        j.putInt("Duration", recipe.duration());
        j.putInt("Progress", 0);
        j.putLong("SupplyPos", worldPosition.relative(facing.getOpposite()).asLong());
        j.putString("SupplyFace", facing.getName());
        j.put("Template", template.save(new CompoundTag()));
        j.put("Blueprint", inputs.getItem(0).copyWithCount(1).save(level.registryAccess()));
        var escrow = new ListTag();
        for (var debit : plan.debits()) escrow.add(debit.stack().save(level.registryAccess()));
        j.put("Materials", escrow);
        var guiMaterials = new ListTag();
        for (var requirement : plan.requirements()) {
            var row = new CompoundTag();
            row.putString("Item", requirement.representative().toString());
            row.putInt("Required", requirement.required());
            guiMaterials.add(row);
        }
        j.put("GuiMaterials", guiMaterials);
        // All candidate validation precedes ownership/mutation. The server thread serializes
        // parallel machines.
        try {
            repository().putBuilderJob(id, j);
            repo.save(asset);
            if (repo.peekById(id) == null) {
                repository().removeBuilderJob(id);
                return reject("error");
            }
        } catch (RuntimeException failed) {
            repository().removeBuilderJob(id);
            repo.discardConstruction(id);
            cn.or15.cargoverse.CargoVerseMod.LOGGER.error(
                    "Builder could not reserve asset", failed);
            return reject("error");
        }
        if (!CargoBuilderMaterials.take(this, materialSource, plan)) {
            repository().removeBuilderJob(id);
            repo.discardConstruction(id);
            return reject("materials");
        }
        inputs.removeItem(0, 1);
        jobId = id;
        cachedRecipe = recipe;
        missingMaterials = false;
        owner = player.getUUID();
        frozen = template;
        progress = 0;
        duration = recipe.duration();
        name = def.displayName();
        outputOrigin = volume.origin();
        rotation = turn.ordinal();
        preview = makePreview(server, j);
        status = "printing";
        updated();
        return true;
    }

    private boolean reject(String why) {
        status = why;
        updated();
        return false;
    }

    public static Rotation turn(Direction facing) {
        return switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    public static AABB bounds(CompoundTag j) {
        var o = BlockPos.of(j.getLong("Origin"));
        return new AABB(
                net.minecraft.world.phys.Vec3.atLowerCornerOf(o),
                net.minecraft.world.phys.Vec3.atLowerCornerOf(
                        o.offset(j.getInt("X"), j.getInt("Y"), j.getInt("Z"))));
    }

    public static void tick(Level level, BlockPos p, BlockState state, CargoBuilderBlockEntity be) {
        if (!(level instanceof ServerLevel server)) return;
        be.reconcile();
        var j = be.job();
        if (j == null) {
            if (be.jobId != 0) {
                be.jobId = 0;
                be.preview = CargoStructurePreviewSnapshot.EMPTY;
                be.status = "idle";
                be.updated();
            } else if (level.getGameTime() % 20 == 0) be.idlePreview(server);
            return;
        }
        var asset = CargoInstanceRepository.get(server).peekById(be.jobId);
        if (asset == null) {
            be.status = "error";
            return;
        }
        be.progress = j.getInt("Progress");
        be.duration = j.getInt("Duration");
        be.outputOrigin = BlockPos.of(j.getLong("Origin"));
        be.rotation = j.getInt("Rotation");
        be.name = asset.displayName();
        if (be.preview.isEmpty()) be.preview = makePreview(server, j);
        if (asset.physical() != null) {
            be.complete(j);
            return;
        }
        if (!cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess.isStatic(level, p)) {
            if (!be.status.equals("static")) {
                be.status = "static";
                be.updated();
            }
            return;
        }
        if (be.progress < be.duration) {
            j.putInt("Progress", ++be.progress);
            be.repository().markBuilderJobsChanged();
            be.status = "printing";
            if (be.progress % 20 == 0) be.updated();
            return;
        }
        // Loaded game time only. Unloading/restarting preserves this counter and cannot reset it.
        int waiting = Math.min(MAX_OUTPUT_WAIT_TICKS, Math.max(0, j.getInt("OutputWaitTicks")) + 1);
        j.putInt("OutputWaitTicks", waiting);
        be.repository().markBuilderJobsChanged();
        if (waiting >= MAX_OUTPUT_WAIT_TICKS) {
            be.cancelTimedOut(j);
            return;
        }
        if (level.getGameTime() % 20 != 0) return;
        var size = new Vec3i(j.getInt("X"), j.getInt("Y"), j.getInt("Z"));
        var check = CargoSpawnAreaValidator.validate(server, be.outputOrigin, size);
        if (!check.clear()) {
            if (!be.status.equals(check.failureCode())) {
                be.status = check.failureCode();
                be.updated();
            }
            return;
        }
        if (be.frozen == null) {
            be.frozen = new StructureTemplate();
            be.frozen.load(level.holderLookup(Registries.BLOCK), j.getCompound("Template"));
        }
        try {
            var result =
                    CargoContainerSpawner.spawnPrepared(
                            server,
                            asset.withStatus("active", ""),
                            BlockPos.of(j.getLong("Center")),
                            be.frozen,
                            Rotation.values()[be.rotation]);
            if (result.success()) be.complete(j);
            else {
                be.status = "error";
                be.updated();
            }
        } catch (RuntimeException failure) {
            cn.or15.cargoverse.CargoVerseMod.LOGGER.error(
                    "Builder output failed {}", be.jobId, failure);
            be.status = "error";
            be.updated();
        }
    }

    private void cancelTimedOut(CompoundTag j) {
        long cancelled = jobId;
        // Release ownership before touching external inventory, so retries cannot refund twice.
        if (repository().removeBuilderJob(cancelled) == null) return;
        jobId = 0;
        CargoInstanceRepository.get((ServerLevel) level).discardConstruction(cancelled);
        CargoBuilderMaterials.refundEscrow(this, j);
        var blueprint = ItemStack.parseOptional(level.registryAccess(), j.getCompound("Blueprint"));
        if (inputs.getItem(0).isEmpty()) inputs.setItem(0, blueprint);
        else Block.popResource(level, worldPosition, blueprint);
        progress = 0;
        duration = 0;
        frozen = null;
        preview = CargoStructurePreviewSnapshot.EMPTY;
        cachedRecipe = null;
        materialLines = List.of();
        missingMaterials = false;
        status = "idle";
        updated();
    }

    private void complete(CompoundTag j) {
        var paper = CargoBlueprints.blank();
        repository().removeBuilderJob(jobId);
        jobId = 0;
        inputs.setItem(0, paper);
        frozen = null;
        preview = CargoStructurePreviewSnapshot.EMPTY;
        status = "complete";
        updated();
    }

    /** Called exactly once by block replacement, including explosions and ordinary breaking. */
    public void dismantle() {
        if (!(level instanceof ServerLevel server)) return;
        reconcile();
        var j = job();
        if (j != null) {
            var asset = CargoInstanceRepository.get(server).peekById(jobId);
            boolean delivered = asset != null && asset.physical() != null;
            var removed = repository().removeBuilderJob(jobId);
            if (removed != null) {
                if (!delivered) {
                    var rows = removed.getList("Materials", Tag.TAG_COMPOUND);
                    for (int i = 0; i < rows.size(); i++)
                        Block.popResource(
                                level,
                                worldPosition,
                                ItemStack.parseOptional(
                                        level.registryAccess(), rows.getCompound(i)));
                    CargoInstanceRepository.get(server).discardConstruction(jobId);
                }
                Block.popResource(
                        level,
                        worldPosition,
                        delivered
                                ? CargoBlueprints.blank()
                                : ItemStack.parseOptional(
                                        level.registryAccess(), removed.getCompound("Blueprint")));
            }
            jobId = 0;
        }
        Containers.dropContents(level, worldPosition, inputs);
        inputs.clearContent();
        preview = CargoStructurePreviewSnapshot.EMPTY;
    }

    private void idlePreview(ServerLevel server) {
        var recipe =
                CargoManufacturingRecipes.INSTANCE.get(CargoBlueprints.recipe(inputs.getItem(0)));
        if ("complete".equals(status) && recipe != null && cachedRecipe == recipe) return;
        if (recipe == null) {
            if (!preview.isEmpty()
                    || !name.isEmpty()
                    || missingMaterials
                    || !materialLines.isEmpty()) {
                preview = CargoStructurePreviewSnapshot.EMPTY;
                name = "";
                cachedRecipe = null;
                missingMaterials = false;
                status = "idle";
                materialLines = java.util.List.of();
                updated();
            }
            return;
        }
        var lines = new java.util.ArrayList<String>();
        var assessed = CargoBuilderMaterials.assess(this);
        if (missingMaterials == assessed.sufficient()) {
            missingMaterials = !assessed.sufficient();
            updated();
        }
        for (var need : assessed.requirements())
            lines.add(
                    need.ingredient().displayLabel()
                            + " "
                            + need.allocated()
                            + "/"
                            + need.required());
        if (!lines.equals(materialLines)) {
            materialLines = java.util.List.copyOf(lines);
            updated();
        }
        if (cachedRecipe == recipe && !preview.isEmpty()) return;
        cachedRecipe = recipe;
        var offer = CargoContainerOfferService.resolve(recipe.container().toString()).orElse(null);
        if (offer == null) return;
        var template = server.getStructureManager().get(offer.container().template()).orElse(null);
        if (template == null) return;
        var facing = getBlockState().getValue(cn.or15.cargoverse.block.CargoBuilderBlock.FACING);
        var rot = turn(facing);
        var size = template.getSize(rot);
        if ((long) size.getX() * size.getY() * size.getZ() > 32768) return;
        var center = outputCenter(facing, size);
        var j = new CompoundTag();
        j.put("Template", template.save(new CompoundTag()));
        j.putInt("Rotation", rot.ordinal());
        j.putInt("X", size.getX());
        j.putInt("Y", size.getY());
        j.putInt("Z", size.getZ());
        preview = makePreview(server, j);
        rotation = rot.ordinal();
        outputOrigin = CargoSpawnAreaValidator.templateVolume(center, size).origin();
        name = offer.container().displayName();
        if ("complete".equals(status)) status = "idle";
        progress = 0;
        duration = recipe.duration();
        updated();
    }

    /** Preview and reservation share the same output volume behind the operating face. */
    private BlockPos outputCenter(Direction facing, Vec3i size) {
        int depth = facing.getAxis() == Direction.Axis.X ? size.getX() : size.getZ();
        return worldPosition.relative(facing.getOpposite(), depth / 2 + 2).above();
    }

    private static CargoStructurePreviewSnapshot makePreview(ServerLevel server, CompoundTag j) {
        var raw = j.getCompound("Template");
        var palette = raw.getList("palette", Tag.TAG_COMPOUND);
        var rows = raw.getList("blocks", Tag.TAG_COMPOUND);
        var blocks = new ArrayList<CargoStructurePreviewSnapshot.PreviewBlock>();
        var rot = Rotation.values()[j.getInt("Rotation")];
        var t = new StructureTemplate();
        t.load(server.holderLookup(Registries.BLOCK), raw);
        var base = t.getZeroPositionWithTransform(BlockPos.ZERO, Mirror.NONE, rot);
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompound(i);
            var xyz = row.getList("pos", Tag.TAG_INT);
            var at =
                    StructureTemplate.transform(
                                    new BlockPos(xyz.getInt(0), xyz.getInt(1), xyz.getInt(2)),
                                    Mirror.NONE,
                                    rot,
                                    BlockPos.ZERO)
                            .offset(base);
            var state =
                    NbtUtils.readBlockState(
                                    server.holderLookup(Registries.BLOCK),
                                    palette.getCompound(row.getInt("state")))
                            .rotate(rot);
            if (!state.isAir() && !state.is(Blocks.STRUCTURE_VOID))
                blocks.add(
                        new CargoStructurePreviewSnapshot.PreviewBlock(
                                at.getX(), at.getY(), at.getZ(), Block.getId(state)));
        }
        return new CargoStructurePreviewSnapshot(
                j.getInt("X"), j.getInt("Y"), j.getInt("Z"), 0, blocks);
    }

    private boolean rejectPlayer(ServerPlayer player,String state,String message,Object... args) {
        player.displayClientMessage(Component.translatable(message,args),true);
        return reject(state);
    }

    public void updated() {
        setChanged();
        if (level != null)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.cargo_builder");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
        return new CargoBuilderMenu(id, inv, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID("Owner", owner);
        tag.putLong("Job", jobId);
        var rows = new ListTag();
        for (int i = 0; i < inputs.getContainerSize(); i++) {
            var row = new CompoundTag();
            row.putInt("Slot", i);
            if (!inputs.getItem(i).isEmpty()) row.put("Item", inputs.getItem(i).save(registries));
            rows.add(row);
        }
        tag.put("Inputs", rows);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        reconciled = false;
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        jobId = tag.getLong("Job");
        if (tag.contains("Inputs")) {
            inputs.clearContent();
            var rows = tag.getList("Inputs", Tag.TAG_COMPOUND);
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getCompound(i);
                int slot = row.getInt("Slot");
                if (slot >= 0 && slot < inputs.getContainerSize())
                    inputs.setItem(
                            slot, ItemStack.parseOptional(registries, row.getCompound("Item")));
            }
        }
        if (tag.contains("DisplayedBlueprint")) syncedBlueprint = ItemStack.parseOptional(registries,tag.getCompound("DisplayedBlueprint"));
        else if (level != null && level.isClientSide) syncedBlueprint = ItemStack.EMPTY;
        if (tag.contains("MaterialLines")) {
            var lines = tag.getList("MaterialLines", Tag.TAG_STRING);
            materialLines =
                    java.util.stream.IntStream.range(0, Math.min(8, lines.size()))
                            .mapToObj(lines::getString)
                            .toList();
        }
        if (tag.contains("Preview")) {
            missingMaterials = tag.getBoolean("MissingMaterials");
            var receivedPreview = CargoStructurePreviewSnapshot.readFromTag(tag.getCompound("Preview"));
            // Progress updates resend the same geometry. Retain its identity for the render cache.
            if (!preview.equals(receivedPreview)) preview = receivedPreview;
            progress = tag.getInt("Progress");
            duration = tag.getInt("Duration");
            status = tag.getString("State");
            name = tag.getString("Name");
            outputOrigin = BlockPos.of(tag.getLong("Origin"));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putLong("Job", jobId);
        var blueprint = displayedBlueprint();
        tag.put("DisplayedBlueprint", blueprint.isEmpty() ? new CompoundTag() : blueprint.save(registries));
        tag.put("Preview", preview.saveToTag());
        tag.putInt("Progress", progress);
        tag.putInt("Duration", duration);
        tag.putString("State", status);
        tag.putString("Name", name);
        tag.putBoolean("MissingMaterials", missingMaterials);
        tag.putLong("Origin", outputOrigin.asLong());
        var lines = new ListTag();
        materialLines.forEach(line -> lines.add(StringTag.valueOf(line)));
        tag.put("MaterialLines", lines);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<
                    net.minecraft.network.protocol.game.ClientGamePacketListener>
            getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
