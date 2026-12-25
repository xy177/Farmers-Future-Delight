package xy177.farmersfuturedelight.common.world.nether;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

final class NetherFossils {
    private static final int CACHE_LIMIT = 256;
    private static final List<Template> TEMPLATES = templates();
    private static final Fossil NO_FOSSIL = new Fossil(0, 0, 0, null, null, null);
    private final long seed;
    private final NetherBiomeSource biomes;
    private final Long2ObjectLinkedOpenHashMap<Fossil> fossils = new Long2ObjectLinkedOpenHashMap<>(CACHE_LIMIT);

    NetherFossils(long seed, NetherBiomeSource biomes) {
        this.seed = seed;
        this.biomes = biomes;
    }

    public static void place(Fossil fossil, Bone block, ChunkPrimer primer, int chunkX, int chunkZ, boolean airOnly) {
        int x = fossil.x + block.x;
        int y = fossil.y + block.y;
        int z = fossil.z + block.z;
        if (x >> 4 == chunkX && z >> 4 == chunkZ && y >= 0 && y < NetherGeneration.GENERATION_HEIGHT
            && (!airOnly || primer.getBlockState(x & 15, y, z & 15).getBlock() == Blocks.AIR)) {
            primer.setBlockState(x & 15, y, z & 15, block.state);
        }
    }

    public static List<Template> templates() {
        List<Template> result = new ArrayList<>();
        for (int index = 1; index <= 14; index++) {
            String path = "/assets/farmers_future_delight/worldgen/26_4/nether/structure/fossil_" + index + ".nbt";
            try (InputStream stream = NetherFossils.class.getResourceAsStream(path)) {
                if (stream == null) throw new IllegalStateException("Missing Nether fossil: " + path);
                NBTTagCompound template = CompressedStreamTools.readCompressed(stream);
                NBTTagList palette = template.getTagList("palette", 10);
                List<IBlockState> states = new ArrayList<>();
                for (int state = 0; state < palette.tagCount(); state++) {
                    NBTTagCompound entry = palette.getCompoundTagAt(state);
                    if (entry.hasKey("id", 8)) entry.setString("Name", entry.getString("id"));
                    if (entry.hasKey("properties", 10)) entry.setTag("Properties", entry.getCompoundTag("properties"));
                    states.add(NBTUtil.readBlockState(entry));
                }
                NBTTagList blocks = template.getTagList("blocks", 10);
                List<Bone> bones = new ArrayList<>();
                for (int block = 0; block < blocks.tagCount(); block++) {
                    NBTTagCompound entry = blocks.getCompoundTagAt(block);
                    IBlockState state = states.get(entry.getInteger("state"));
                    if (state.getBlock() != Blocks.BONE_BLOCK) continue;
                    NBTTagList pos = entry.getTagList("pos", 3);
                    bones.add(new Bone(pos.getIntAt(0), pos.getIntAt(1), pos.getIntAt(2), state));
                }
                NBTTagList size = template.getTagList("size", 3);
                result.add(new Template(bones, size.getIntAt(0), size.getIntAt(1), size.getIntAt(2)));
            } catch (IOException exception) {
                throw new IllegalStateException("Cannot read Nether fossil: " + path, exception);
            }
        }
        return result;
    }

    public static boolean isValleyTerrain(Block block, IBlockState soulSoil) {
        return block == Blocks.NETHERRACK || block == Blocks.SOUL_SAND || (soulSoil != null && block == soulSoil.getBlock());
    }

    static FFDStructureBeard terrain(List<Fossil> fossils, int chunkX, int chunkZ) {
        List<StructureBoundingBox> bounds = new ArrayList<>(fossils.size());
        for (Fossil fossil : fossils) bounds.add(fossil.bounds);
        return FFDStructureBeard.thin(chunkX, chunkZ, 0, NetherGeneration.GENERATION_HEIGHT, bounds);
    }

    static void apply(List<Fossil> fossils, ChunkPrimer primer, int chunkX, int chunkZ) {
        for (Fossil fossil : fossils) {
            for (Bone bone : fossil.bones) place(fossil, bone, primer, chunkX, chunkZ, false);
            if (fossil.driedGhast != null) place(fossil, fossil.driedGhast, primer, chunkX, chunkZ, true);
        }
    }

    void visitMaterials(Consumer<IBlockState> output) {
        for (int index = 0; index < FFDEnumValues.ROTATION_COUNT; index++) {
            Rotation rotation = FFDEnumValues.rotation(index);
            for (Template template : TEMPLATES) {
                for (Bone bone : template.bones) output.accept(bone.state.withRotation(rotation));
            }
            output.accept(FFDBlocks.DRIED_GHAST.getDefaultState().withRotation(rotation));
        }
    }

    void populate(World world, int chunkX, int chunkZ) {
        if ((chunkX & 1) != 0 || (chunkZ & 1) != 0) return;
        Random random = random(chunkX, chunkZ);
        int x = chunkX * 16 + 8 + random.nextInt(16);
        int z = chunkZ * 16 + 8 + random.nextInt(16);
        int height = world.provider.getActualHeight();
        int y = 32 + random.nextInt(height - 34);
        if (biomes.get(x, y, z) != FFDVerticalBiome.SOUL_SAND_VALLEY) return;

        IBlockState soulSoil = FFDItems.effectiveBlockState(FFDBlocks.SOUL_SOIL);
        BlockPos floor = new BlockPos(x, y, z);
        while (floor.getY() > 32) {
            if (isValleyTerrain(world.getBlockState(floor).getBlock(), soulSoil) && world.isAirBlock(floor.up())) break;
            floor = floor.down();
        }
        if (floor.getY() <= 32) return;
        Fossil fossil = fossil(random, x, floor.getY() + 1, z);
        BlockPos origin = floor.up();
        for (Bone bone : fossil.bones) {
            BlockPos pos = origin.add(bone.x, bone.y, bone.z);
            if (pos.getY() >= height || !world.isBlockLoaded(pos, false)
                || biomes.get(pos.getX(), pos.getY(), pos.getZ()) != FFDVerticalBiome.SOUL_SAND_VALLEY
                || (!world.isAirBlock(pos) && !isValleyTerrain(world.getBlockState(pos).getBlock(), soulSoil))) return;
        }
        for (Bone bone : fossil.bones) {
            world.setBlockState(origin.add(bone.x, bone.y, bone.z), bone.state, 2 | 16);
        }
        if (fossil.driedGhast != null) {
            BlockPos pos = origin.add(fossil.driedGhast.x, fossil.driedGhast.y, fossil.driedGhast.z);
            if (world.isBlockLoaded(pos, false) && world.isAirBlock(pos)) {
                world.setBlockState(pos, fossil.driedGhast.state, 2 | 16);
            }
        }
    }

    public Random random(int chunkX, int chunkZ) {
        Random random = new Random(seed);
        long first = random.nextLong();
        long second = random.nextLong();
        random.setSeed((chunkX * first) ^ (chunkZ * second) ^ seed);
        return random;
    }

    List<Fossil> prepare(int chunkX, int chunkZ) {
        List<Fossil> result = new ArrayList<>();
        int minX = chunkX * 16;
        int minZ = chunkZ * 16;
        for (int sourceX = chunkX - 2; sourceX <= chunkX + 2; sourceX++) {
            if ((sourceX & 1) != 0) continue;
            for (int sourceZ = chunkZ - 2; sourceZ <= chunkZ + 2; sourceZ++) {
                if ((sourceZ & 1) != 0) continue;
                long key = (sourceX & 0xFFFFFFFFL) | (long) sourceZ << 32;
                Fossil fossil = fossils.getAndMoveToLast(key);
                if (fossil == null) {
                    fossil = create(sourceX, sourceZ);
                    fossils.putAndMoveToLast(key, fossil);
                    if (fossils.size() > CACHE_LIMIT) fossils.removeFirst();
                }
                if (fossil != NO_FOSSIL && fossil.bounds.intersectsWith(minX - 11, minZ - 11, minX + 26, minZ + 26)) {
                    result.add(fossil);
                }
            }
        }
        return result;
    }

    public Fossil create(int chunkX, int chunkZ) {
        Random random = random(chunkX, chunkZ);
        int x = chunkX * 16 + random.nextInt(16);
        int z = chunkZ * 16 + random.nextInt(16);
        int seaLevel = NetherGeneration.SEA_LEVEL;
        int height = NetherGeneration.GENERATION_HEIGHT;
        int y = 32 + random.nextInt(height - 34);
        float[] column = new float[height];
        NetherNoise.column(biomes.noise().lattice(chunkX, chunkZ), x & 15, z & 15, column);
        while (y > seaLevel) {
            boolean air = column[y--] <= 0;
            if (air && column[y] > 0) break;
        }
        if (y <= seaLevel || biomes.sample(x >> 2, y >> 2, z >> 2) != FFDVerticalBiome.SOUL_SAND_VALLEY)
            return NO_FOSSIL;
        return fossil(random, x, y, z);
    }

    public Fossil fossil(Random random, int x, int y, int z) {
        Rotation rotation = FFDEnumValues.rotation(random.nextInt(4));
        Template template = TEMPLATES.get(random.nextInt(TEMPLATES.size()));
        List<Bone> bones = new ArrayList<>(template.bones.size());
        for (Bone bone : template.bones) {
            int rotatedX = rotation == Rotation.CLOCKWISE_90 ? -bone.z
                : rotation == Rotation.COUNTERCLOCKWISE_90 ? bone.z
                : rotation == Rotation.CLOCKWISE_180 ? -bone.x : bone.x;
            int rotatedZ = rotation == Rotation.CLOCKWISE_90 ? bone.x
                : rotation == Rotation.COUNTERCLOCKWISE_90 ? -bone.x
                : rotation == Rotation.CLOCKWISE_180 ? -bone.z : bone.z;
            bones.add(new Bone(rotatedX, bone.y, rotatedZ, bone.state.withRotation(rotation)));
        }
        BlockPos corner = new BlockPos(template.width - 1, template.height - 1, template.depth - 1).rotate(rotation);
        int minX = Math.min(0, corner.getX());
        int minZ = Math.min(0, corner.getZ());
        int spanX = Math.abs(corner.getX()) + 1;
        int spanZ = Math.abs(corner.getZ()) + 1;
        BlockPos center = new BlockPos(x + minX + spanX / 2, y + template.height / 2, z + minZ + spanZ / 2);
        long positionSeed = NetherMaterialNoise.positionSeed(center.getX(), center.getY(), center.getZ());
        Random placement = new Random(new Random(seed).nextLong() ^ positionSeed);
        Bone ghast = null;
        if (placement.nextFloat() < 0.5F) {
            int ghastX = minX + placement.nextInt(spanX);
            int ghastZ = minZ + placement.nextInt(spanZ);
            boolean occupied = bones.stream().anyMatch(bone -> bone.x == ghastX && bone.y == 0 && bone.z == ghastZ);
            if (!occupied) {
                ghast = new Bone(ghastX, 0, ghastZ, FFDBlocks.DRIED_GHAST.getDefaultState()
                                                                         .withRotation(FFDEnumValues.rotation(placement.nextInt(4))));
            }
        }
        StructureBoundingBox bounds = new StructureBoundingBox(x + minX, y, z + minZ,
            x + minX + spanX - 1, y + template.height - 1, z + minZ + spanZ - 1);
        return new Fossil(x, y, z, bounds, bones, ghast);
    }

    private static final class Template {
        final List<Bone> bones;
        final int width;
        final int height;
        final int depth;

        Template(List<Bone> bones, int width, int height, int depth) {
            this.bones = bones;
            this.width = width;
            this.height = height;
            this.depth = depth;
        }
    }

    static final class Fossil {
        final int x;
        final int y;
        final int z;
        final StructureBoundingBox bounds;
        final List<Bone> bones;
        final Bone driedGhast;

        Fossil(int x, int y, int z, StructureBoundingBox bounds, List<Bone> bones, Bone driedGhast) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.bounds = bounds;
            this.bones = bones;
            this.driedGhast = driedGhast;
        }
    }

    private static final class Bone {
        final int x;
        final int y;
        final int z;
        final IBlockState state;

        Bone(int x, int y, int z, IBlockState state) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.state = state;
        }
    }
}
