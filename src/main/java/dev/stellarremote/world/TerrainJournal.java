package dev.stellarremote.world;

import dev.stellarremote.StellarRemote;
import dev.stellarremote.blocks.AnomalyBlocks;
import dev.stellarremote.config.ServerConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.dimension.DimensionType;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Saves the change plan before the first block edit. Restores in reverse order
 * and only replaces the recorded result when it is still present.
 */
public final class TerrainJournal extends PersistentState {
    private static final String SAVE_ID = "stellar_remote_terrain";
    private static final int MAX_HISTORY = 6;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;
    private static final TagKey<Block> EDITABLE = TagKey.of(RegistryKeys.BLOCK, StellarRemote.id("crater_replaceable"));

    private record Edit(BlockPos pos, BlockState before, BlockState after) {}
    private record Plan(UUID id, BlockPos center, int radius, boolean autoRestore, long delay,
                        List<Edit> edits, List<CraterShape.Column> columns, int columnIndex) {}

    private static final class Job {
        UUID id;
        BlockPos center;
        int radius;
        int cursor;
        long restoreAt = Long.MAX_VALUE;
        boolean restoring;
        boolean complete;
        boolean autoRestore;
        long delay;
        final List<Edit> edits = new ArrayList<>();
    }

    private final List<Job> jobs = new ArrayList<>();
    private Plan planning;

    private TerrainJournal() {}

    public static TerrainJournal get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TerrainJournal::read, TerrainJournal::new, SAVE_ID);
    }

    public boolean start(UUID id, BlockPos center, long seed, ServerConfig config) {
        int radius = config.craterRadius + 3;
        if (planning != null || jobs.size() >= MAX_HISTORY) return false;
        for (Job job : jobs) {
            double distance = Math.hypot(job.center.getX() - center.getX(), job.center.getZ() - center.getZ());
            if (distance <= radius + job.radius) return false;
        }
        planning = new Plan(id, center, radius, config.restoreTerrain, 20L * config.restorationDelaySeconds,
            new ArrayList<>(), CraterShape.columns(center, seed, config.craterRadius, config.craterDepth), 0);
        return true;
    }

    public int restoreAll() {
        int scheduled = planning == null ? 0 : 1;
        planning = null;
        for (Job job : jobs) {
            if (!job.restoring) {
                beginRestore(job);
                scheduled++;
            }
        }
        if (scheduled > 0) markDirty();
        return scheduled;
    }

    public void tick(ServerWorld world, ServerConfig config) {
        int budget = config.terrainEditsPerTick;
        if (!config.modifyTerrain) planning = null;
        if (planning != null) buildPlan(world, Math.max(8, budget / 5));
        for (int i = 0; i < jobs.size() && budget > 0; ) {
            Job job = jobs.get(i);
            if (!config.modifyTerrain && !job.restoring && job.cursor < job.edits.size()) {
                // An owner disabling edits can still let the recorded result restore.
                job.cursor = job.edits.size();
                if (job.autoRestore) beginRestore(job);
                markDirty();
            }
            if (!job.restoring && world.getTime() >= job.restoreAt) {
                beginRestore(job);
                markDirty();
            }
            int size = job.edits.size();
            int attempt = Math.min(budget, size - job.cursor);
            budget -= attempt;
            for (int n = 0; n < attempt; n++) {
                int index = job.restoring ? size - 1 - job.cursor : job.cursor;
                Edit edit = job.edits.get(index);
                if (!world.isChunkLoaded(edit.pos.getX() >> 4, edit.pos.getZ() >> 4)) {
                    // Resume when the next affected chunk is loaded.
                    break;
                }
                BlockState from = job.restoring ? edit.after : edit.before;
                BlockState to = job.restoring ? edit.before : edit.after;
                if (world.getBlockState(edit.pos).equals(from) && world.getBlockEntity(edit.pos) == null) {
                    world.setBlockState(edit.pos, to, FLAGS);
                }
                job.cursor++;
                markDirty();
            }
            if (job.cursor == size) {
                if (job.restoring) {
                    jobs.remove(i);
                    markDirty();
                    continue;
                }
                if (!job.complete) {
                    job.complete = true;
                    markDirty();
                }
                if (job.autoRestore && job.restoreAt == Long.MAX_VALUE) {
                    job.restoreAt = world.getTime() + job.delay;
                    markDirty();
                }
            }
            i++;
        }
    }

    private static void beginRestore(Job job) {
        job.restoring = true;
        job.cursor = 0;
    }

    private void buildPlan(ServerWorld world, int columnsPerTick) {
        Plan plan = planning;
        int stop = Math.min(plan.columnIndex + columnsPerTick, plan.columns.size());
        for (int i = plan.columnIndex; i < stop; i++) {
            planColumn(world, plan, plan.columns.get(i));
        }
        if (stop < plan.columns.size()) {
            planning = new Plan(plan.id, plan.center, plan.radius, plan.autoRestore, plan.delay,
                plan.edits, plan.columns, stop);
            return;
        }
        planning = null;
        if (plan.edits.isEmpty()) return;
        Job job = new Job();
        job.id = plan.id;
        job.center = plan.center;
        job.radius = plan.radius;
        job.autoRestore = plan.autoRestore;
        job.delay = plan.delay;
        job.edits.addAll(plan.edits);
        jobs.add(job);
        markDirty();
        Path root = world.getServer().getSavePath(WorldSavePath.ROOT);
        Path file = DimensionType.getSaveDirectory(world.getRegistryKey(), root).resolve("data/" + SAVE_ID + ".dat");
        save(file.toFile());
        if (isDirty()) {
            jobs.remove(job);
            StellarRemote.LOG.error("Skipped crater {} because its restoration journal could not be saved", plan.id);
        }
    }

    @Override
    public void save(File file) {
        if (!isDirty()) return;
        Path target = file.toPath();
        Path temp = null;
        try {
            Files.createDirectories(target.getParent());
            temp = Files.createTempFile(target.getParent(), SAVE_ID, ".tmp");
            NbtCompound wrapper = new NbtCompound();
            wrapper.put("data", writeNbt(new NbtCompound()));
            NbtHelper.putDataVersion(wrapper);
            NbtIo.writeCompressed(wrapper, temp.toFile());
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            setDirty(false);
        } catch (IOException e) {
            StellarRemote.LOG.error("Could not save crater journal {}", target.getFileName(), e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException e) {
                    StellarRemote.LOG.warn("Could not remove temporary crater journal {}", temp.getFileName(), e);
                }
            }
        }
    }

    private static void planColumn(ServerWorld world, Plan plan, CraterShape.Column column) {
        int x = column.x();
        int z = column.z();
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return;
        int ceiling = Math.min(world.getTopY() - 2, plan.center.getY() + 6);
        int searchBottom = Math.max(world.getBottomY() + 1, plan.center.getY() - 12);
        BlockPos top = new BlockPos(x, ceiling, z);
        while (top.getY() >= searchBottom && world.getBlockState(top).isAir()) top = top.down();
        if (top.getY() < searchBottom || !world.getWorldBorder().contains(top) || !mayEdit(world, top)) return;

        int removed = 0;
        int depth = Math.min(column.depth(), top.getY() - world.getBottomY() - 1);
        while (removed < depth && mayEdit(world, top.down(removed))) removed++;
        if (removed == 0) return;
        BlockPos floor = top.down(removed - 1);
        int spire = column.spire();
        for (int dy = removed - 1; dy >= 1; dy--) {
            BlockPos pos = floor.up(dy);
            BlockState replacement = dy <= spire ? spireState(dy, spire) : Blocks.AIR.getDefaultState();
            plan.edits.add(new Edit(pos, world.getBlockState(pos), replacement));
        }
        BlockState material = switch (column.material()) {
            case 1 -> AnomalyBlocks.VIOLET_STONE.getDefaultState();
            case 2 -> AnomalyBlocks.PALE_STONE.getDefaultState();
            case 3 -> AnomalyBlocks.FRACTURE.getDefaultState();
            default -> AnomalyBlocks.UMBRAL_STONE.getDefaultState();
        };
        plan.edits.add(new Edit(floor, world.getBlockState(floor), material));
        for (int dy = removed; dy <= spire; dy++) {
            BlockPos pos = floor.up(dy);
            if (world.isOutOfHeightLimit(pos) || !world.getBlockState(pos).isAir() || hasUnstableNeighbor(world, pos)) break;
            plan.edits.add(new Edit(pos, world.getBlockState(pos), spireState(dy, spire)));
        }
    }

    private static BlockState spireState(int height, int maximum) {
        return (height == maximum ? AnomalyBlocks.SPIRE : AnomalyBlocks.VIOLET_STONE).getDefaultState();
    }

    private static boolean mayEdit(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.isIn(EDITABLE) && !(state.getBlock() instanceof FallingBlock) && state.getFluidState().isEmpty()
            && !state.hasBlockEntity() && world.getBlockEntity(pos) == null && !hasUnstableNeighbor(world, pos);
    }

    private static boolean hasUnstableNeighbor(ServerWorld world, BlockPos pos) {
        for (var direction : net.minecraft.util.math.Direction.values()) {
            BlockPos neighbor = pos.offset(direction);
            if (!world.isChunkLoaded(neighbor.getX() >> 4, neighbor.getZ() >> 4)
                || !world.getFluidState(neighbor).isEmpty()
                || world.getBlockState(neighbor).getBlock() instanceof FallingBlock) return true;
        }
        return false;
    }

    private static TerrainJournal read(NbtCompound nbt) {
        TerrainJournal state = new TerrainJournal();
        NbtList list = nbt.getList("Jobs", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound data = list.getCompound(i);
            if (!data.containsUuid("Id")) continue;
            Job job = new Job();
            job.id = data.getUuid("Id");
            job.center = BlockPos.fromLong(data.getLong("Center"));
            job.radius = data.getInt("Radius");
            job.restoring = data.getBoolean("Restoring");
            job.complete = data.getBoolean("Complete");
            job.autoRestore = data.getBoolean("Auto");
            job.delay = data.getLong("Delay");
            job.restoreAt = data.getLong("RestoreAt");
            NbtList edits = data.getList("Edits", NbtElement.COMPOUND_TYPE);
            for (int j = 0; j < edits.size(); j++) {
                NbtCompound edit = edits.getCompound(j);
                job.edits.add(new Edit(BlockPos.fromLong(edit.getLong("Pos")),
                    NbtHelper.toBlockState(Registries.BLOCK.getReadOnlyWrapper(), edit.getCompound("Before")),
                    NbtHelper.toBlockState(Registries.BLOCK.getReadOnlyWrapper(), edit.getCompound("After"))));
            }
            // Replaying is idempotent and covers a crash between a world save and a journal save.
            if ((job.complete || job.restoreAt != Long.MAX_VALUE) && !job.restoring) job.cursor = job.edits.size();
            state.jobs.add(job);
        }
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList list = new NbtList();
        for (Job job : jobs) {
            NbtCompound data = new NbtCompound();
            data.putUuid("Id", job.id);
            data.putLong("Center", job.center.asLong());
            data.putInt("Radius", job.radius);
            data.putBoolean("Restoring", job.restoring);
            data.putBoolean("Complete", job.complete);
            data.putBoolean("Auto", job.autoRestore);
            data.putLong("RestoreAt", job.restoreAt);
            data.putLong("Delay", job.delay);
            NbtList edits = new NbtList();
            for (Edit edit : job.edits) {
                NbtCompound cell = new NbtCompound();
                cell.putLong("Pos", edit.pos.asLong());
                cell.put("Before", NbtHelper.fromBlockState(edit.before));
                cell.put("After", NbtHelper.fromBlockState(edit.after));
                edits.add(cell);
            }
            data.put("Edits", edits);
            list.add(data);
        }
        nbt.put("Jobs", list);
        return nbt;
    }
}
