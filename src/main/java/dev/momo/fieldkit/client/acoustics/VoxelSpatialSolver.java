package dev.momo.fieldkit.client.acoustics;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Tactical Voxel Spatial Acoustics Solver:
 *  1) Direct-path DDA raycast with per-material acoustic absorption (wool/wood/glass/stone/metal).
 *  2) Rainbow Six Siege-inspired bounded 3D voxel portal diffraction BFS:
 *     routes obstructed sound through open doorways, windows, hallways, and breaches,
 *     bending the virtual OpenAL 3D emitter position toward the visible portal exit!
 *  3) Vertical elevation timbre cue (ceiling thump upstairs vs hollow crispness downstairs).
 *
 * Runs strictly on the client main thread (100% thread-safe with Chunk/Sodium) using
 * preallocated primitive buffers (zero per-sound heap allocation during BFS).
 */
public final class VoxelSpatialSolver {
    private static final int MAX_GRID_CELLS = 10_000;
    private static final int MAX_BFS_VISITS = 850;
    private static final int MAX_PATH_STEPS = 54;
    private static final double MAX_DIFFRACTION_DIST = 46.0;

    private static final int[] DX = { 1, -1, 0, 0, 0, 0 };
    private static final int[] DY = { 0, 0, 1, -1, 0, 0 };
    private static final int[] DZ = { 0, 0, 0, 0, 1, -1 };

    // Preallocated scratch buffers (client main thread only)
    private static final int[] QUEUE = new int[MAX_GRID_CELLS];
    private static final int[] PARENT = new int[MAX_GRID_CELLS];
    private static final short[] STEPS = new short[MAX_GRID_CELLS];
    private static final int[] STAMP = new int[MAX_GRID_CELLS];
    private static int currentStamp = 1;

    private static final BlockPos.MutableBlockPos TMP_POS = new BlockPos.MutableBlockPos();

    public record Result(
        Vec3 virtualPos,
        float effectiveOcclusion, // 0.0 (clear) .. 1.0 (heavily muffled)
        float directOcclusion,
        float filterGain,         // Direct path broadband gain (occlusion attenuation)
        float filterGainLF,       // Direct path low-frequency gain (elevation + wall warmth)
        float filterGainHF,       // Direct path high-frequency gain (wall muffling + air absorption + elevation)
        boolean portalDiffracted, // True if R6 portal path beat brute-force wall penetration
        float acousticPathDist    // Acoustic travel distance (meters)
    ) {
        public static Result clear(Vec3 pos, float dist) {
            float airHf = Mth.clamp(1.0f - dist * 0.0055f, 0.52f, 1.0f);
            return new Result(pos, 0.0f, 0.0f, 1.0f, 1.0f, airHf, false, dist);
        }
    }

    private VoxelSpatialSolver() {}

    public static Result solve(Level level, Vec3 listenerEye, Vec3 soundPos, boolean enableDiffraction) {
        double dx = soundPos.x - listenerEye.x;
        double dy = soundPos.y - listenerEye.y;
        double dz = soundPos.z - listenerEye.z;
        double directDist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (directDist < 1.15 || level == null) {
            return Result.clear(soundPos, (float) directDist);
        }

        // 1) Direct line-of-sight material absorption raycast
        float directAbsorb = raycastAbsorption(level, listenerEye, soundPos, directDist);
        float directOcc = Mth.clamp(1.0f - (float) Math.exp(-directAbsorb * 0.72), 0.0f, 0.98f);

        Vec3 virtualPos = soundPos;
        float effectiveOcc = directOcc;
        boolean diffracted = false;
        float pathDist = (float) directDist;

        // 2) Rainbow Six Siege portal/corridor diffraction when line-of-sight is blocked
        if (enableDiffraction && directOcc > 0.20f && directDist <= MAX_DIFFRACTION_DIST) {
            DiffractionHit hit = solvePortalDiffraction(level, listenerEye, soundPos, directDist);
            if (hit != null) {
                float detour = hit.pathLength / (float) Math.max(1.0, directDist);
                // Diffraction around an open door/corner loses much less HF than brute wall penetration
                float diffOcc = Mth.clamp((detour - 1.0f) * 0.52f + 0.05f, 0.05f, 0.80f);
                if (diffOcc < directOcc - 0.04f) {
                    effectiveOcc = diffOcc;
                    diffracted = true;
                    pathDist = hit.pathLength;
                    // Bend apparent emitter direction smoothly toward the visible portal/doorway exit
                    Vec3 toPortal = hit.portalExit.subtract(listenerEye);
                    double portalLen = toPortal.length();
                    if (portalLen > 0.25) {
                        Vec3 portalDir = toPortal.scale(1.0 / portalLen);
                        Vec3 trueDir = new Vec3(dx, dy, dz).scale(1.0 / directDist);
                        // Stronger bend when the direct wall is thick; smooth blend near open doorways
                        float bendWeight = Mth.clamp((directOcc - diffOcc) * 1.35f, 0.35f, 0.90f);
                        Vec3 blendedDir = trueDir.scale(1.0 - bendWeight).add(portalDir.scale(bendWeight)).normalize();
                        virtualPos = listenerEye.add(blendedDir.scale(pathDist));
                    }
                }
            }
        }

        // 3) Vertical elevation cue (distinguish upstairs ceiling footsteps vs downstairs floor footsteps)
        float elevSin = (float) (dy / Math.max(1.0, directDist));
        float elevLf = 1.0f;
        float elevHf = 1.0f;
        if (dy > 2.2 && elevSin > 0.24f) {
            // Upstairs: slightly darker ceiling thump + warm low-mid body
            float t = Mth.clamp((elevSin - 0.24f) / 0.65f, 0.0f, 1.0f);
            elevHf = Mth.lerp(t, 1.0f, 0.72f);
            elevLf = Mth.lerp(t, 1.0f, 1.08f);
        } else if (dy < -2.2 && elevSin < -0.24f) {
            // Downstairs: slightly lighter bass + crisper hollow resonance
            float t = Mth.clamp((-elevSin - 0.24f) / 0.65f, 0.0f, 1.0f);
            elevLf = Mth.lerp(t, 1.0f, 0.78f);
            elevHf = Mth.lerp(t, 1.0f, 1.05f);
        }

        // 4) Combine occlusion + air absorption + vertical elevation into OpenAL EFX bandpass params
        float airHf = Mth.clamp(1.0f - pathDist * 0.0055f, 0.48f, 1.0f);
        float wallGain = Mth.clamp(1.0f - effectiveOcc * 0.62f, 0.22f, 1.0f);
        float wallHf = Mth.clamp((float) Math.pow(1.0f - effectiveOcc, 1.85), 0.06f, 1.0f);
        float wallLf = Mth.clamp(1.0f - effectiveOcc * 0.16f, 0.72f, 1.0f);

        float gainHF = Mth.clamp(wallHf * airHf * elevHf, 0.05f, 1.0f);
        float gainLF = Mth.clamp(wallLf * elevLf, 0.35f, 1.0f);

        return new Result(virtualPos, effectiveOcc, directOcc, wallGain, gainLF, gainHF, diffracted, pathDist);
    }

    /** Fast 3D DDA voxel traversal accumulating material-weighted acoustic absorption. */
    private static float raycastAbsorption(Level level, Vec3 from, Vec3 to, double dist) {
        int startX = Mth.floor(from.x), startY = Mth.floor(from.y), startZ = Mth.floor(from.z);
        int endX = Mth.floor(to.x), endY = Mth.floor(to.y), endZ = Mth.floor(to.z);

        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;

        int stepX = dx > 0 ? 1 : (dx < 0 ? -1 : 0);
        int stepY = dy > 0 ? 1 : (dy < 0 ? -1 : 0);
        int stepZ = dz > 0 ? 1 : (dz < 0 ? -1 : 0);

        double tDeltaX = stepX != 0 ? Math.abs(1.0 / dx) : 1e9;
        double tDeltaY = stepY != 0 ? Math.abs(1.0 / dy) : 1e9;
        double tDeltaZ = stepZ != 0 ? Math.abs(1.0 / dz) : 1e9;

        double tMaxX = stepX > 0 ? (startX + 1.0 - from.x) * tDeltaX : (stepX < 0 ? (from.x - startX) * tDeltaX : 1e9);
        double tMaxY = stepY > 0 ? (startY + 1.0 - from.y) * tDeltaY : (stepY < 0 ? (from.y - startY) * tDeltaY : 1e9);
        double tMaxZ = stepZ > 0 ? (startZ + 1.0 - from.z) * tDeltaZ : (stepZ < 0 ? (from.z - startZ) * tDeltaZ : 1e9);

        int x = startX, y = startY, z = startZ;
        double prevT = 0.0;
        float totalAbsorb = 0.0f;

        int maxSteps = Math.min(96, (int) (dist * 2.5) + 4);
        for (int i = 0; i < maxSteps; i++) {
            double nextT;
            int nx = x, ny = y, nz = z;
            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                nextT = tMaxX;
                tMaxX += tDeltaX;
                nx += stepX;
            } else if (tMaxY <= tMaxZ) {
                nextT = tMaxY;
                tMaxY += tDeltaY;
                ny += stepY;
            } else {
                nextT = tMaxZ;
                tMaxZ += tDeltaZ;
                nz += stepZ;
            }

            double clampedT = Math.min(nextT, 1.0);
            // Skip listener cell and sound emitter's own cell (e.g., floor block under a footstep)
            boolean isEndpoint = (x == startX && y == startY && z == startZ) || (x == endX && y == endY && z == endZ);
            if (!isEndpoint && clampedT > prevT) {
                TMP_POS.set(x, y, z);
                BlockState state = level.getBlockState(TMP_POS);
                float absorb = blockAbsorption(level, TMP_POS, state);
                if (absorb > 0.0f) {
                    double segLen = (clampedT - prevT) * dist;
                    totalAbsorb += absorb * (float) segLen;
                    if (totalAbsorb >= 5.5f) return totalAbsorb;
                }
            }
            if (clampedT >= 1.0 || (x == endX && y == endY && z == endZ)) break;
            prevT = clampedT;
            x = nx; y = ny; z = nz;
        }
        return totalAbsorb;
    }

    private record DiffractionHit(Vec3 portalExit, float pathLength) {}

    /**
     * Bounded 3D BFS finding the shortest air/open-door acoustic path between sound and listener,
     * then locating the furthest waypoint visible to the listener (the doorway/corridor corner).
     */
    private static DiffractionHit solvePortalDiffraction(Level level, Vec3 listenerEye, Vec3 soundPos, double directDist) {
        int lx = Mth.floor(listenerEye.x), ly = Mth.floor(listenerEye.y), lz = Mth.floor(listenerEye.z);
        int sx = Mth.floor(soundPos.x), sy = Mth.floor(soundPos.y), sz = Mth.floor(soundPos.z);

        // Nudge sound start cell into nearest air cell (footsteps often fire slightly inside floor/stairs)
        if (!isAirPassable(level, sx, sy, sz)) {
            if (isAirPassable(level, sx, sy + 1, sz)) sy += 1;
            else {
                boolean found = false;
                for (int d = 0; d < 6; d++) {
                    if (isAirPassable(level, sx + DX[d], sy + DY[d], sz + DZ[d])) {
                        sx += DX[d]; sy += DY[d]; sz += DZ[d];
                        found = true;
                        break;
                    }
                }
                if (!found) return null;
            }
        }
        if (!isAirPassable(level, lx, ly, lz)) return null;

        int marginXZ = 6;
        int marginY = 3;
        int minX = Math.min(lx, sx) - marginXZ;
        int maxX = Math.max(lx, sx) + marginXZ;
        int minY = Math.min(ly, sy) - marginY;
        int maxY = Math.max(ly, sy) + marginY;
        int minZ = Math.min(lz, sz) - marginXZ;
        int maxZ = Math.max(lz, sz) + marginXZ;

        int sizeX = maxX - minX + 1;
        int sizeY = maxY - minY + 1;
        int sizeZ = maxZ - minZ + 1;
        int totalCells = sizeX * sizeY * sizeZ;
        if (totalCells <= 0 || totalCells > MAX_GRID_CELLS) {
            // Shrink margin slightly for longer distances to stay strictly within zero-GC budget
            marginXZ = 3;
            marginY = 2;
            minX = Math.min(lx, sx) - marginXZ; maxX = Math.max(lx, sx) + marginXZ;
            minY = Math.min(ly, sy) - marginY;  maxY = Math.max(ly, sy) + marginY;
            minZ = Math.min(lz, sz) - marginXZ; maxZ = Math.max(lz, sz) + marginXZ;
            sizeX = maxX - minX + 1; sizeY = maxY - minY + 1; sizeZ = maxZ - minZ + 1;
            totalCells = sizeX * sizeY * sizeZ;
            if (totalCells <= 0 || totalCells > MAX_GRID_CELLS) return null;
        }

        int stamp = ++currentStamp;
        if (stamp == Integer.MAX_VALUE) {
            java.util.Arrays.fill(STAMP, 0);
            currentStamp = 1;
            stamp = 1;
        }

        int strideZ = sizeX;
        int strideY = sizeX * sizeZ;
        int startIdx = (sy - minY) * strideY + (sz - minZ) * strideZ + (sx - minX);
        int goalIdx = (ly - minY) * strideY + (lz - minZ) * strideZ + (lx - minX);
        if (startIdx == goalIdx) return null;

        int maxStepsAllowed = Math.min(MAX_PATH_STEPS, (int) (directDist * 1.9 + 10));
        int head = 0, tail = 0;
        QUEUE[tail++] = startIdx;
        STAMP[startIdx] = stamp;
        PARENT[startIdx] = -1;
        STEPS[startIdx] = 0;

        boolean reached = false;
        int visited = 0;
        while (head < tail && visited < MAX_BFS_VISITS) {
            int cur = QUEUE[head++];
            visited++;
            if (cur == goalIdx) {
                reached = true;
                break;
            }
            int curStep = STEPS[cur];
            if (curStep >= maxStepsAllowed) continue;

            int cy = cur / strideY;
            int rem = cur - cy * strideY;
            int cz = rem / strideZ;
            int cx = rem - cz * strideZ;

            for (int d = 0; d < 6; d++) {
                int nx = cx + DX[d], ny = cy + DY[d], nz = cz + DZ[d];
                if (nx < 0 || nx >= sizeX || ny < 0 || ny >= sizeY || nz < 0 || nz >= sizeZ) continue;
                int nIdx = ny * strideY + nz * strideZ + nx;
                if (STAMP[nIdx] == stamp) continue;

                int wx = minX + nx, wy = minY + ny, wz = minZ + nz;
                if (nIdx != goalIdx && !isAirPassable(level, wx, wy, wz)) {
                    STAMP[nIdx] = stamp; // Mark blocked so we don't re-query BlockState
                    continue;
                }
                STAMP[nIdx] = stamp;
                PARENT[nIdx] = cur;
                STEPS[nIdx] = (short) (curStep + 1);
                QUEUE[tail++] = nIdx;
            }
        }
        if (!reached) return null;

        // Walk back from listener -> sound along the shortest air path to find the portal exit
        // (the furthest path waypoint that still has a clean line-of-sight from the listener!)
        int node = PARENT[goalIdx];
        Vec3 bestPortal = soundPos;
        int prevNode = goalIdx;
        float euclideanPathLen = 0.0f;
        Vec3 prevVec = listenerEye;

        int walkGuard = 0;
        while (node != -1 && walkGuard++ <= MAX_PATH_STEPS + 2) {
            int ny = node / strideY;
            int rem = node - ny * strideY;
            int nz = rem / strideZ;
            int nx = rem - nz * strideZ;
            Vec3 cellCenter = new Vec3(minX + nx + 0.5, minY + ny + 0.5, minZ + nz + 0.5);
            euclideanPathLen += (float) cellCenter.distanceTo(prevVec);
            prevVec = cellCenter;

            // Check if this waypoint is directly visible from listenerEye (sparse check every node up to first corner)
            double dToListener = cellCenter.distanceTo(listenerEye);
            if (dToListener > 0.6 && raycastAbsorption(level, listenerEye, cellCenter, dToListener) < 0.22f) {
                bestPortal = cellCenter;
            }
            prevNode = node;
            node = PARENT[node];
        }
        // Smooth out Manhattan stair-stepping (~0.88 diagonal correction factor, never shorter than directDist)
        float smoothPathLen = Math.max((float) directDist, euclideanPathLen * 0.88f);
        return new DiffractionHit(bestPortal, smoothPathLen);
    }

    private static boolean isAirPassable(Level level, int x, int y, int z) {
        TMP_POS.set(x, y, z);
        BlockState state = level.getBlockState(TMP_POS);
        if (state.isAir()) return true;
        if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN)) return true;
        if (state.getBlock() instanceof TrapDoorBlock && state.getValue(TrapDoorBlock.OPEN)) return true;
        if (state.getBlock() instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN)) return true;
        if (state.getBlock() instanceof IronBarsBlock || state.getBlock() instanceof FenceBlock) return true;
        return state.getCollisionShape(level, TMP_POS).isEmpty();
    }

    /** Material acoustic absorption coefficient per meter of penetration. */
    public static float blockAbsorption(Level level, BlockPos pos, BlockState state) {
        if (state.isAir()) return 0.0f;
        var block = state.getBlock();
        if (block instanceof DoorBlock && state.getValue(DoorBlock.OPEN)) return 0.0f;
        if (block instanceof TrapDoorBlock && state.getValue(TrapDoorBlock.OPEN)) return 0.0f;
        if (block instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN)) return 0.0f;
        if (block instanceof CarpetBlock) return 0.12f;
        if (block instanceof LeavesBlock) return 0.16f;
        if (block instanceof IronBarsBlock || block instanceof FenceBlock) return 0.08f;
        if (state.getCollisionShape(level, pos).isEmpty()) {
            return state.getFluidState().isEmpty() ? 0.0f : 0.35f;
        }
        if (block instanceof TransparentBlock || state.is(Blocks.GLASS) || state.is(Blocks.GLASS_PANE)) {
            return 0.30f;
        }
        if (state.is(BlockTags.WOOL) || state.is(Blocks.HAY_BLOCK) || state.is(Blocks.SPONGE)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.SNOW_BLOCK)) {
            return 0.96f;
        }
        if (block instanceof DoorBlock || block instanceof TrapDoorBlock) {
            return 0.48f;
        }
        if (state.is(BlockTags.PLANKS) || state.is(BlockTags.LOGS) || state.is(BlockTags.WOODEN_SLABS)
                || state.is(BlockTags.WOODEN_STAIRS)) {
            return 0.45f;
        }
        if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN) || state.is(Blocks.BEDROCK)
                || state.is(Blocks.REINFORCED_DEEPSLATE)) {
            return 1.15f;
        }
        SoundType st = state.getSoundType(level, pos, null);
        if (st == SoundType.METAL || st == SoundType.ANVIL || st == SoundType.NETHERITE_BLOCK || st == SoundType.COPPER) {
            return 0.85f;
        }
        if (st == SoundType.GLASS) return 0.30f;
        if (st == SoundType.WOOD || st == SoundType.BAMBOO_WOOD) return 0.45f;
        if (st == SoundType.WOOL || st == SoundType.SNOW || st == SoundType.MOSS) return 0.88f;
        if (st == SoundType.GRASS || st == SoundType.GRAVEL || st == SoundType.SAND || st == SoundType.ROOTED_DIRT) {
            return 0.65f;
        }
        return 0.72f; // Stone / concrete / brick / default solid
    }
}
