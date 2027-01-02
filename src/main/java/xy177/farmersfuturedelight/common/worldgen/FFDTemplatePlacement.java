package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockCarpet;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.fluids.Fluid;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockFutureFlower;
import xy177.farmersfuturedelight.common.fluid.FFDFluidIds;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Height;
import xy177.farmersfuturedelight.common.worldgen.FFDJigsawPlacement.FrozenFluid;
import xy177.farmersfuturedelight.common.worldgen.FFDJigsawPlacement.FrozenLayer;
import xy177.farmersfuturedelight.common.worldgen.FFDJigsawPlacement.FrozenPiece;

import java.util.Comparator;

final class FFDTemplatePlacement {
    private FFDFeatureBuffer area;
    private StructureBoundingBox clip;
    private final FFDFeature.Extensions extensions;
    private final Long2ObjectLinkedOpenHashMap<Template.BlockInfo> deferred = new Long2ObjectLinkedOpenHashMap<>();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    FFDTemplatePlacement(FFDFeature.View source, FFDFeature.Extensions extensions, FFDJigsawFeatures.Settings settings) {
        area = new FFDFeatureBuffer(source, settings);
        this.extensions = extensions;
    }

    void place(FrozenPiece[] pieces, FFDFeature.Plan plan, int ordinal) {
        for (int i = 0; i < pieces.length; i++) {
            FrozenPiece piece = pieces[i];
            if (piece.external != null) {
                if (extensions == null) throw new IllegalStateException("Missing external village component handler");
                extensions.component(area, i, piece.external.copy());
                continue;
            }
            PlacementSettings settings = new PlacementSettings().setRotation(piece.rotation)
                    .setIgnoreEntities(false);
            for (FrozenLayer layer : piece.layers) {
                if (layer.feature != null) {
                    FFDJigsawFeatures.placePrivate(area, layer.feature, piece.origin, piece.seed, extensions);
                } else {
                    placeBlocks(piece, layer, settings);
                }
            }
            for (FrozenLayer layer : piece.layers) {
                if (layer.fluids.length != 0) placeFluids(piece, layer, settings);
            }
            placeAttachments();
            deferred.clear();
        }
        if (!area.isEmpty()) area.emit(plan, plan.atomic(ordinal));
    }

    /**
     * Place one physical chunk of a jigsaw. Template cells, notifications and external
     * structure pieces use the physical chunk bounds. Embedded configured features
     * instead run once at their anchor, with their native one-chunk write halo.
     */
    void placeChunk(FrozenPiece[] pieces, FFDFeature.Plan plan, int ordinal, int targetX, int targetZ) {
        FFDFeature.View source = area;
        FFDJigsawFeatures.Settings features = area.features;
        StructureBoundingBox target = new StructureBoundingBox(targetX << 4, source.minY(), targetZ << 4,
            (targetX << 4) + 15, source.maxYExclusive() - 1, (targetZ << 4) + 15);
        clip = new StructureBoundingBox(target.minX - 1, target.minY, target.minZ - 1,
            target.maxX + 1, target.maxY, target.maxZ + 1);
        FFDFeature.ObjectPlan output = plan.atomic(ordinal);
        FFDFeature.ObjectPlan local = new FFDFeature.ObjectPlan() {
            @Override
            public void set(int x, int y, int z, IBlockState expected, IBlockState state) {
                if (contains(target, x, y, z)) output.set(x, y, z, expected, state);
            }

            @Override
            public void reserve(int x, int y, int z) {
                if (contains(target, x, y, z)) output.reserve(x, y, z);
            }

            @Override
            public void effect(int i, String type, int x, int y, int z, IBlockState expected, NBTTagCompound data) {
                if (contains(target, x, y, z)) output.effect(i, type, x, y, z, expected, data);
            }
        };
        for (int i = 0; i < pieces.length; i++) {
            FrozenPiece piece = pieces[i];
            if (piece.external != null) {
                if ((piece.origin.getX() >> 4) == targetX && (piece.origin.getZ() >> 4) == targetZ) {
                    area = new FFDFeatureBuffer(source, features);
                    if (extensions == null)
                        throw new IllegalStateException("Missing external village component handler");
                    extensions.component(area, i, piece.external.copy());
                    if (!area.isEmpty()) area.emit(plan, output);
                }
                continue;
            }
            boolean hasTemplate = piece.bounds.intersectsWith(clip);
            if (!hasTemplate) {
                for (FrozenLayer layer : piece.layers) {
                    for (Template.EntityInfo entity : layer.entities) {
                        BlockPos pos = new BlockPos(entityPosition(piece, entity));
                        if (includes(pos.getX(), pos.getZ())) hasTemplate = true;
                    }
                }
            }
            PlacementSettings settings = null;
            if (hasTemplate) {
                area = new FFDFeatureBuffer(source, features);
                settings = new PlacementSettings().setRotation(piece.rotation).setIgnoreEntities(false);
            }
            for (FrozenLayer layer : piece.layers) {
                if (layer.feature != null) {
                    if ((piece.origin.getX() >> 4) == targetX && (piece.origin.getZ() >> 4) == targetZ) {
                        FFDFeatureBuffer featureArea = new FFDFeatureBuffer(source, features);
                        FFDJigsawFeatures.placePrivate(featureArea, layer.feature, piece.origin, piece.seed, extensions);
                        if (!featureArea.isEmpty()) featureArea.emit(plan, output);
                    }
                } else if (hasTemplate) {
                    placeBlocks(piece, layer, settings);
                }
            }
            if (hasTemplate) {
                for (FrozenLayer layer : piece.layers) {
                    if (layer.fluids.length != 0) placeFluids(piece, layer, settings);
                }
                placeAttachments();
                deferred.clear();
                if (!area.isEmpty()) area.emit(plan, local);
            }
        }
    }

    private static boolean contains(StructureBoundingBox bounds, int x, int y, int z) {
        return x >= bounds.minX && x <= bounds.maxX && y >= bounds.minY && y <= bounds.maxY
                && z >= bounds.minZ && z <= bounds.maxZ;
    }

    private boolean includes(int x, int z) {
        return clip == null || x >= clip.minX && x <= clip.maxX && z >= clip.minZ && z <= clip.maxZ;
    }
    private void placeBlocks(FrozenPiece piece, FrozenLayer layer, PlacementSettings settings) {
        Template.BlockInfo[] blocks = layer.blocks;
        Template.BlockInfo[] capped = null;
        if (layer.capped) {
            capped = new Template.BlockInfo[blocks.length];
            for (int i = 0; i < blocks.length; i++) {
                Template.BlockInfo block = blocks[i];
                BlockPos pos = piece.origin.add(Template.transformedBlockPos(settings, block.pos));
                capped[i] = process(piece, layer, pos, block);
            }
            FFDStructureProcessors.finalizeBlocks(layer.processors, area, area.seed(), piece.origin, settings, capped);
        }
        BlockPos dx = Template.transformedBlockPos(settings, BlockPos.ORIGIN.east());
        BlockPos dz = Template.transformedBlockPos(settings, BlockPos.ORIGIN.south());
        BlockPos.MutableBlockPos target = new BlockPos.MutableBlockPos();
        ObjectArrayList<Template.BlockInfo> projected = layer.projected ? new ObjectArrayList<>() : null;
        Rotation inverse = FFDJigsawPlacement.inverse(piece.rotation);
        int min = area.minY(), max = area.maxYExclusive();
        for (int i = 0; i < blocks.length; i++) {
            Template.BlockInfo block = blocks[i];
            int x = piece.origin.getX() + dx.getX() * block.pos.getX() + dz.getX() * block.pos.getZ();
            int z = piece.origin.getZ() + dx.getZ() * block.pos.getX() + dz.getZ() * block.pos.getZ();
            int y = piece.origin.getY() + block.pos.getY();
            if (!includes(x, z)) continue;
            target.setPos(x, y, z);
            if (!layer.projected && (y < min || y >= max)) continue;
            Template.BlockInfo result = capped == null ? process(piece, layer, target, block) : capped[i];
            if (result == null || result.blockState.getBlock() == Blocks.STRUCTURE_VOID
                    || layer.ignoreAir && result.blockState.getBlock() == Blocks.AIR) continue;
            if (layer.projected) {
                y = area.height(Height.WORLD_SURFACE_WG, x, z) - 1 + block.pos.getY();
                target.setY(y);
            }
            if (y < min || y >= max) continue;
            IBlockState state = result.blockState;
            if (state.getBlock() instanceof BlockBed || FFDJigsawPlacement.isAttachment(state)) {
                deferred.put(target.toLong(), FFDStructureProcessors.at(result, target.toImmutable(), state));
                continue;
            }
            if (!deferred.isEmpty()) deferred.remove(target.toLong());
            if (area.get(x, y, z) != state) removeUnsupported(target, state);
            IBlockState local = state.withRotation(inverse).withMirror(Mirror.NONE);
            if (projected != null) {
                projected.add(FFDStructureProcessors.at(result, target.toImmutable(), local));
            } else if (local.getBlock() != Blocks.STRUCTURE_BLOCK) {
                put(target, local.withMirror(Mirror.NONE).withRotation(piece.rotation), result, piece.rotation);
            }
        }
        if (projected != null) {
            Object[] values = projected.elements();
            int count = projected.size();
            for (int i = 0; i < count; i++) {
                Template.BlockInfo selected = (Template.BlockInfo) values[i];
                if (selected.blockState.getBlock() != Blocks.STRUCTURE_BLOCK) {
                    put(selected.pos, selected.blockState.withMirror(Mirror.NONE).withRotation(piece.rotation),
                            selected, piece.rotation);
                }
            }
            for (int i = 0; i < count; i++) {
                Template.BlockInfo selected = (Template.BlockInfo) values[i];
                BlockPos pos = selected.pos;
                area.notifyTemplate(pos.getX(), pos.getY(), pos.getZ(), selected.blockState.getBlock(),
                        selected.tileentityData != null);
            }
        } else {
            for (Template.BlockInfo original : layer.originals) {
                int y = piece.origin.getY() + original.pos.getY();
                if (y < min || y >= max) continue;
                int x = piece.origin.getX() + dx.getX() * original.pos.getX() + dz.getX() * original.pos.getZ();
                int z = piece.origin.getZ() + dx.getZ() * original.pos.getX() + dz.getZ() * original.pos.getZ();
                if (!includes(x, z)) continue;
                area.notifyTemplate(FFDFeature.NOTIFY, x, y, z, original.blockState.getBlock(),
                        original.tileentityData != null, layer.trialNotifications);
            }
        }
        for (Template.EntityInfo entity : layer.entities) {
            Vec3d position = entityPosition(piece, entity);
            BlockPos pos = new BlockPos(position);
            if (!includes(pos.getX(), pos.getZ()) || pos.getY() < area.minY() || pos.getY() >= area.maxYExclusive())
                continue;
            int biomeY = MathHelper.floor(position.y + 0.5D);
            NBTTagCompound payload = new NBTTagCompound();
            payload.setTag("Data", entity.entityData.copy());
            payload.setDouble("X", position.x);
            payload.setDouble("Y", position.y);
            payload.setDouble("Z", position.z);
            payload.setByte("Rotation", FFDTransformIds.rotation(piece.rotation));
            area.actor(FFDFeature.ENTITY, pos, biomeY, payload);
        }
    }

    static Vec3d entityPosition(FrozenPiece piece, Template.EntityInfo entity) {
        return FFDJigsawEntities.transform(entity.pos, Mirror.NONE, piece.rotation)
                .addVector(piece.origin.getX(), piece.origin.getY(), piece.origin.getZ());
    }

    private Template.BlockInfo process(FrozenPiece piece, FrozenLayer layer, BlockPos target, Template.BlockInfo block) {
        if (block.blockState.getBlock() == Blocks.STRUCTURE_VOID
                || piece.trial && block.blockState.getBlock() == Blocks.STRUCTURE_BLOCK) return null;
        IBlockState transformed = block.blockState.withMirror(Mirror.NONE).withRotation(piece.rotation);
        if (transformed != block.blockState) block = new Template.BlockInfo(block.pos, transformed, block.tileentityData);
        for (FFDStructureProcessors.Processor processor : layer.processors) {
            block = processor.apply(area, target, block);
            if (block == null) return null;
        }
        return block;
    }

    private void put(BlockPos pos, IBlockState state, Template.BlockInfo block, Rotation rotation) {
        boolean tile = block.tileentityData != null && state.getBlock().hasTileEntity(state);
        IBlockState old = area.getBlockState(pos);
        if (tile || old != state) TemplateBlockActions.put(area, pos, old, state, tile, 2);
        else area.reserve(pos);
        if (!tile) return;
        NBTTagCompound payload = new NBTTagCompound();
        FFDStructureProcessors.writeTile(block, payload);
        payload.setByte("Rotation", FFDTransformIds.rotation(rotation));
        if (!(state.getBlock() instanceof BlockBed)) payload.setByte("Mirror", FFDTransformIds.mirror(Mirror.NONE));
        area.effect(FFDFeature.TILE, pos, payload);
        if (state.getBlock() instanceof BlockBed) {
            NBTTagCompound update = FFDFeature.notification(state.getBlock(), FFDNotification.BLOCK_UPDATE);
            area.effect(FFDFeature.NOTIFY, pos, update);
        }
    }

    private void placeFluids(FrozenPiece piece, FrozenLayer layer, PlacementSettings settings) {
        for (FrozenFluid entry : layer.fluids) {
            Fluid fluid = entry.fluid;
            if (fluid == null || !area.features.fluids.contains(fluid)) continue;
            BlockPos local = entry.local;
            BlockPos pos = piece.origin.add(Template.transformedBlockPos(settings, local));
            if (!includes(pos.getX(), pos.getZ())) continue;
            if (layer.projected) pos = new BlockPos(pos.getX(),
                    area.height(Height.WORLD_SURFACE_WG, pos.getX(), pos.getZ()) - 1 + local.getY(), pos.getZ());
            if (!includes(pos.getX(), pos.getZ()) || pos.getY() < area.minY() || pos.getY() >= area.maxYExclusive())
                continue;
            IBlockState host = area.getBlockState(pos);
            if (area.hasFluid(pos.getX(), pos.getY(), pos.getZ())) continue;
            IBlockState wet = WaterloggedBlockApi.withWaterlogged(host, true);
            if (wet == null && !area.features.additional(host.getBlock())) continue;
            if (wet != null) {
                area.updateHost(pos, wet);
                TemplateBlockActions.observers(area, pos, wet.getBlock());
            } else {
                area.notifyTemplate(pos.getX(), pos.getY(), pos.getZ(), host.getBlock(), false);
            }
            NBTTagCompound data = new NBTTagCompound();
            FFDFluidIds.write(data, fluid);
            area.effect(FFDFeature.FLUID, pos, data);
        }
    }

    private boolean supported(IBlockState attachment, BlockPos support, IBlockState state, EnumFacing face) {
        Block block = attachment.getBlock();
        if (block instanceof IPlantable) return state.getBlock().canSustainPlant(state, area, support,
                EnumFacing.UP, (IPlantable) block);
        if (block instanceof BlockTorch) return face == EnumFacing.UP
                ? state.getBlock().canPlaceTorchOnTop(state, area, support) : state.isSideSolid(area, support, face);
        return !state.getBlock().isAir(state, area, support);
    }

    private void removeUnsupported(BlockPos target, IBlockState state) {
        for (EnumFacing face : EnumFacing.VALUES) {
            cursor.setPos(target.getX() + face.getFrontOffsetX(), target.getY() + face.getFrontOffsetY(),
                    target.getZ() + face.getFrontOffsetZ());
            IBlockState adjacent = area.getBlockState(cursor);
            if (!FFDJigsawPlacement.isAttachment(adjacent)
                    || face != (adjacent.getBlock() instanceof BlockTorch
                        ? adjacent.getValue(BlockTorch.FACING) : EnumFacing.UP)
                    || supported(adjacent, target, state, face)) continue;
            if (adjacent.getBlock() instanceof BlockDoublePlant
                    && area.getBlockState(cursor.up()).getBlock() == adjacent.getBlock()) {
                FFDFeatureAccess.set(area, cursor.up(), Blocks.AIR.getDefaultState(), 2);
            }
            FFDFeatureAccess.set(area, cursor, Blocks.AIR.getDefaultState(), 2);
        }
    }

    private void placeAttachments() {
        if (deferred.isEmpty()) return;
        ObjectArrayList<Template.BlockInfo> sorted = new ObjectArrayList<>(deferred.size());
        for (ObjectIterator<Long2ObjectMap.Entry<Template.BlockInfo>> it = deferred.long2ObjectEntrySet().fastIterator();
             it.hasNext(); ) sorted.add(it.next().getValue());
        sorted.sort(Comparator.comparingInt(entry -> entry.pos.getY()));
        Object[] values = sorted.elements();
        for (int i = 0, count = sorted.size(); i < count; i++) {
            Template.BlockInfo block = (Template.BlockInfo) values[i];
            if (!deferred.containsKey(block.pos.toLong())) continue;
            if (FFDJigsawPlacement.isAttachment(block.blockState)) {
                BlockPos support = FFDJigsawPlacement.attachmentSupport(block.pos, block.blockState);
                if (!canPlace(block, support)) continue;
                FFDFeatureAccess.set(area, block.pos, block.blockState, 2);
            } else {
                Template.BlockInfo other = deferred.get(FFDJigsawPlacement.bedPartner(block).toLong());
                if (other == null || other.blockState.getBlock() != block.blockState.getBlock()
                        || !FFDJigsawPlacement.bedPartner(other).equals(block.pos)
                        || other.blockState.getValue(BlockBed.PART) == block.blockState.getValue(BlockBed.PART)) continue;
                put(block.pos, block.blockState, block, Rotation.NONE);
                put(other.pos, other.blockState, other, Rotation.NONE);
                area.notifyTemplate(block.pos.getX(), block.pos.getY(), block.pos.getZ(), block.blockState.getBlock(), false);
                area.notifyTemplate(other.pos.getX(), other.pos.getY(), other.pos.getZ(), other.blockState.getBlock(), false);
                deferred.remove(other.pos.toLong());
            }
            deferred.remove(block.pos.toLong());
        }
    }

    private boolean canPlace(Template.BlockInfo entry, BlockPos support) {
        Block block = entry.blockState.getBlock();
        if (block instanceof BlockTorch) {
            for (EnumFacing face : BlockTorch.FACING.getAllowedValues()) {
                BlockPos adjacent = entry.pos.offset(face.getOpposite());
                IBlockState state = area.getBlockState(adjacent);
                if (face == EnumFacing.UP ? state.getBlock().canPlaceTorchOnTop(state, area, adjacent)
                        : face != EnumFacing.DOWN && !Block.isExceptBlockForAttachWithPiston(state.getBlock())
                        && state.getBlockFaceShape(area, adjacent, face) == BlockFaceShape.SOLID) return true;
            }
            return false;
        } else if (block instanceof BlockDoublePlant) {
            if (entry.blockState.getValue(BlockDoublePlant.HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) {
                return area.getBlockState(support).getBlock() == block;
            }
            if (area.getBlockState(entry.pos.up()).getBlock() != block) return false;
        } else if (block instanceof BlockCarpet) {
            IBlockState at = area.getBlockState(entry.pos);
            return at.getBlock().isReplaceable(area, entry.pos) && !area.isAirBlock(support);
        } else if (block instanceof BlockFutureFlower) {
            return ((BlockFutureFlower) block).canStayForGeneration(area, entry.pos);
        }
        return supported(entry.blockState, support, area.getBlockState(support), EnumFacing.UP);
    }
}
