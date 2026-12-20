package xy177.farmersfuturedelight.common.advancement;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.ICriterionTrigger;
import net.minecraft.advancements.PlayerAdvancements;
import net.minecraft.advancements.critereon.AbstractCriterionInstance;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.advancements.critereon.ItemPredicates;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;

public final class FFDAdvancements {
    public static final SimpleTrigger WAX_ON = register("wax_on");
    public static final SimpleTrigger WAX_OFF = register("wax_off");
    public static final SimpleTrigger SPYGLASS_AT_PARROT = register("spyglass_at_parrot");
    public static final SimpleTrigger SPYGLASS_AT_GHAST = register("spyglass_at_ghast");
    public static final SimpleTrigger SPYGLASS_AT_DRAGON = register("spyglass_at_dragon");
    public static final SimpleTrigger LIGHTNING_ROD_WITH_VILLAGER_NO_FIRE =
            register("lightning_rod_with_villager_no_fire");
    public static final SimpleTrigger AXOLOTL_IN_A_BUCKET = register("axolotl_in_a_bucket");
    public static final SimpleTrigger TADPOLE_IN_A_BUCKET = register("tadpole_in_a_bucket");
    public static final SimpleTrigger FEED_SNIFFLET = register("feed_snifflet");
    public static final SimpleTrigger SMITHING_RECIPE_CRAFTED = register("smithing_recipe_crafted");
    public static final SimpleTrigger BRUSH_LOOT = register("brush_loot");
    public static final SimpleTrigger BRUSH_ARMADILLO = register("brush_armadillo");
    public static final SimpleTrigger CRAFTER_CRAFTED_CRAFTER = register("crafter_crafted_crafter");
    public static final SimpleTrigger OVEROVERKILL = register("overoverkill");
    public static final SimpleTrigger SPEAR_MANY_MOBS = register("spear_many_mobs");
    public static final SimpleTrigger REMOVE_WOLF_ARMOR = register("remove_wolf_armor");
    public static final SimpleTrigger REPAIR_WOLF_ARMOR = register("repair_wolf_armor");
    public static final SimpleTrigger CRAFT_SHERD_POT = register("craft_sherd_pot");
    public static final SimpleTrigger READ_CHISELED_BOOKSHELF = register("read_chiseled_bookshelf");
    public static final SimpleTrigger ALLAY_DELIVER_ITEM_TO_PLAYER = register("allay_deliver_item_to_player");
    public static final SimpleTrigger ALLAY_DELIVER_CAKE_TO_NOTE_BLOCK = register("allay_deliver_cake_to_note_block");
    public static final SimpleTrigger LEASH_FROG_VARIANT = register("leash_frog_variant");
    public static final SimpleTrigger KILL_MOB_NEAR_SCULK_CATALYST = register("kill_mob_near_sculk_catalyst");
    public static final SimpleTrigger AVOID_VIBRATION = register("avoid_vibration");
    public static final SimpleTrigger KILL_AXOLOTL_TARGET = register("kill_axolotl_target");
    public static final SimpleTrigger WALK_ON_POWDER_SNOW_WITH_LEATHER_BOOTS =
            register("walk_on_powder_snow_with_leather_boots");
    public static final SimpleTrigger RIDE_A_BOAT_WITH_A_GOAT =
            register("ride_a_boat_with_a_goat");
    public static final SimpleTrigger FALL_FROM_WORLD_HEIGHT =
            register("fall_from_world_height");
    public static final SimpleTrigger PLAY_JUKEBOX_IN_MEADOWS =
            register("play_jukebox_in_meadows");
    public static final SimpleTrigger TRADE_AT_WORLD_HEIGHT =
            register("trade_at_world_height");
    public static final SimpleTrigger CONSUME_SWEET_BERRIES =
            register("consume_sweet_berries");
    public static final SimpleTrigger CONSUME_GLOW_BERRIES =
            register("consume_glow_berries");
    public static final SimpleTrigger CONSUME_HONEY_BOTTLE =
            register("consume_honey_bottle");
    public static final SimpleTrigger CONSUME_DRIED_KELP =
            register("consume_dried_kelp");
    public static final SimpleTrigger BRED_BEE = register("bred_bee");
    public static final SimpleTrigger BRED_CAT = register("bred_cat");
    public static final SimpleTrigger BRED_FOX = register("bred_fox");
    public static final SimpleTrigger BRED_PANDA = register("bred_panda");
    public static final SimpleTrigger KILL_PILLAGER = register("kill_pillager");
    public static final SimpleTrigger KILL_RAVAGER = register("kill_ravager");
    public static final SimpleTrigger BEE_OUR_GUEST = register("bee_our_guest");
    public static final SimpleTrigger TOTAL_BEELOCATION = register("total_beelocation");
    public static final SimpleTrigger STICKY_SITUATION = register("sticky_situation");
    public static final SimpleTrigger VOLUNTARY_EXILE = register("voluntary_exile");
    public static final SimpleTrigger HERO_OF_THE_VILLAGE = register("hero_of_the_village");
    public static final SimpleTrigger SHOT_CROSSBOW = register("shot_crossbow");
    public static final SimpleTrigger TWO_BIRDS_ONE_ARROW = register("two_birds_one_arrow");
    public static final SimpleTrigger ARBALISTIC = register("arbalistic");
    private static final Map<String, SimpleTrigger> CAT_VARIANTS = createCatTriggers();
    public static final SimpleTrigger BRED_TURTLE = register("bred_turtle");
    public static final SimpleTrigger BRED_GOAT = register("bred_goat");
    public static final SimpleTrigger BRED_AXOLOTL = register("bred_axolotl");
    public static final SimpleTrigger KILL_PHANTOM = register("kill_phantom");
    public static final SimpleTrigger VISIT_LUSH_CAVES = register("visit_lush_caves");
    public static final SimpleTrigger VISIT_DRIPSTONE_CAVES =
            register("visit_dripstone_caves");
    public static final SimpleTrigger VISIT_MEADOW = register("visit_meadow");
    public static final SimpleTrigger VISIT_GROVE = register("visit_grove");
    public static final SimpleTrigger VISIT_SNOWY_SLOPES = register("visit_snowy_slopes");
    public static final SimpleTrigger VISIT_JAGGED_PEAKS = register("visit_jagged_peaks");
    public static final SimpleTrigger VISIT_FROZEN_PEAKS = register("visit_frozen_peaks");
    public static final SimpleTrigger VISIT_STONY_PEAKS = register("visit_stony_peaks");
    public static final SimpleTrigger FISHY_BUSINESS = register("fishy_business");
    public static final SimpleTrigger TACTICAL_FISHING = register("tactical_fishing");
    public static final SimpleTrigger THROW_TRIDENT = register("throw_trident");
    public static final SimpleTrigger VERY_VERY_FRIGHTENING =
            register("very_very_frightening");
    public static final SimpleTrigger BULLSEYE = register("bullseye");
    public static final SimpleTrigger OBTAIN_ANCIENT_DEBRIS = register("obtain_ancient_debris");
    public static final SimpleTrigger NETHERITE_ARMOR = register("netherite_armor");
    public static final SimpleTrigger USE_LODESTONE = register("use_lodestone");
    public static final SimpleTrigger OBTAIN_CRYING_OBSIDIAN = register("obtain_crying_obsidian");
    public static final SimpleTrigger CHARGE_RESPAWN_ANCHOR = register("charge_respawn_anchor");
    public static final SimpleTrigger RIDE_STRIDER = register("ride_strider");
    public static final SimpleTrigger EXPLORE_NETHER = register("explore_nether");
    public static final SimpleTrigger VISIT_NETHER_WASTES = register("visit_nether_wastes");
    public static final SimpleTrigger VISIT_SOUL_SAND_VALLEY = register("visit_soul_sand_valley");
    public static final SimpleTrigger VISIT_CRIMSON_FOREST = register("visit_crimson_forest");
    public static final SimpleTrigger VISIT_WARPED_FOREST = register("visit_warped_forest");
    public static final SimpleTrigger VISIT_BASALT_DELTAS = register("visit_basalt_deltas");
    public static final SimpleTrigger FIND_BASTION = register("find_bastion");
    public static final SimpleTrigger LOOT_BASTION = register("loot_bastion");
    public static final SimpleTrigger DISTRACT_PIGLIN = register("distract_piglin");
    public static final SimpleTrigger OBTAIN_NETHERITE_HOE = register("obtain_netherite_hoe");
    public static final SimpleTrigger OBTAIN_BLACKSTONE = register("obtain_blackstone");
    public static final SimpleTrigger BRED_HOGLIN = register("bred_hoglin");
    public static final SimpleTrigger BRED_STRIDER = register("bred_strider");
    public static final SimpleTrigger KILL_PIGLIN = register("kill_piglin");
    public static final SimpleTrigger KILL_HOGLIN = register("kill_hoglin");
    public static final SimpleTrigger KILL_ZOGLIN = register("kill_zoglin");

    private FFDAdvancements() {
    }

    public static void init() {
        ItemPredicates.register(new ResourceLocation(FarmerFutureDelight.MODID, "pottery_sherd"),
                json -> new ItemPredicate() {
                    @Override
                    public boolean test(ItemStack stack) {
                        return !stack.isEmpty() && FFDItems.isPotterySherd(stack.getItem());
                    }
                });
    }

    public static void tamedCat(EntityPlayerMP player, String variant) {
        SimpleTrigger trigger = CAT_VARIANTS.get(variant);
        if (trigger != null) {
            trigger.trigger(player);
        }
    }

    public static void completeCatCatalogue(EntityPlayerMP player) {
        for (SimpleTrigger trigger : CAT_VARIANTS.values()) {
            trigger.trigger(player);
        }
    }

    public static Map<String, SimpleTrigger> createCatTriggers() {
        Map<String, SimpleTrigger> triggers = Maps.newLinkedHashMap();
        for (String variant : new String[]{"all_black", "black", "british_shorthair", "calico",
                "jellie", "persian", "ragdoll", "red", "siamese", "tabby", "white"}) {
            triggers.put(variant, register("tame_cat_" + variant));
        }
        return triggers;
    }

    public static void triggerVerticalBiome(EntityPlayerMP player, FFDVerticalBiome biome) {
        if (biome == FFDVerticalBiome.LUSH_CAVES) {
            VISIT_LUSH_CAVES.trigger(player);
        } else if (biome == FFDVerticalBiome.DRIPSTONE_CAVES) {
            VISIT_DRIPSTONE_CAVES.trigger(player);
        } else if (biome == FFDVerticalBiome.MEADOW) {
            VISIT_MEADOW.trigger(player);
        } else if (biome == FFDVerticalBiome.GROVE) {
            VISIT_GROVE.trigger(player);
        } else if (biome == FFDVerticalBiome.SNOWY_SLOPES) {
            VISIT_SNOWY_SLOPES.trigger(player);
        } else if (biome == FFDVerticalBiome.JAGGED_PEAKS) {
            VISIT_JAGGED_PEAKS.trigger(player);
        } else if (biome == FFDVerticalBiome.FROZEN_PEAKS) {
            VISIT_FROZEN_PEAKS.trigger(player);
        } else if (biome == FFDVerticalBiome.STONY_PEAKS) {
            VISIT_STONY_PEAKS.trigger(player);
        }
    }

    public static void checkSpyglassTarget(EntityPlayerMP player) {
        if (!SPYGLASS_AT_PARROT.hasListeners(player)
                && !SPYGLASS_AT_GHAST.hasListeners(player)
                && !SPYGLASS_AT_DRAGON.hasListeners(player)) {
            return;
        }
        Entity target = findLookTarget(player, 100.0D);
        if (target instanceof EntityParrot) {
            SPYGLASS_AT_PARROT.trigger(player);
        } else if (target instanceof EntityGhast) {
            SPYGLASS_AT_GHAST.trigger(player);
        } else if (target instanceof EntityDragon) {
            SPYGLASS_AT_DRAGON.trigger(player);
        }
    }

    public static Entity findLookTarget(EntityPlayerMP player, double range) {
        Vec3d start = player.getPositionEyes(1.0F);
        Vec3d look = player.getLook(1.0F);
        Vec3d end = start.addVector(look.x * range, look.y * range, look.z * range);
        RayTraceResult blockHit = player.world.rayTraceBlocks(start, end, false, true, false);
        double closestDistance = blockHit == null ? range * range
                : start.squareDistanceTo(blockHit.hitVec);
        Entity closest = null;
        AxisAlignedBB searchBox = player.getEntityBoundingBox()
                .expand(look.x * range, look.y * range, look.z * range).grow(1.0D);
        List<Entity> candidates = player.world.getEntitiesInAABBexcluding(player, searchBox,
                FFDAdvancements::isSpyglassTarget);
        for (Entity candidate : candidates) {
            AxisAlignedBB bounds = candidate.getEntityBoundingBox()
                    .grow(candidate.getCollisionBorderSize());
            RayTraceResult intercept = bounds.calculateIntercept(start, end);
            if (bounds.contains(start)) {
                if (closestDistance >= 0.0D) {
                    closest = candidate;
                    closestDistance = 0.0D;
                }
            } else if (intercept != null) {
                double distance = start.squareDistanceTo(intercept.hitVec);
                if (distance < closestDistance) {
                    closest = candidate;
                    closestDistance = distance;
                }
            }
        }
        return closest;
    }

    public static boolean isSpyglassTarget(Entity entity) {
        return entity.isEntityAlive() && (entity instanceof EntityParrot
                || entity instanceof EntityGhast || entity instanceof EntityDragon);
    }

    public static SimpleTrigger register(String name) {
        return CriteriaTriggers.register(new SimpleTrigger(
                new ResourceLocation(FarmerFutureDelight.MODID, name)));
    }

    public static final class SimpleTrigger implements ICriterionTrigger<SimpleTrigger.Instance> {
        private final ResourceLocation id;
        private final Map<PlayerAdvancements, Listeners> listeners = Maps.newHashMap();

        private SimpleTrigger(ResourceLocation id) {
            this.id = id;
        }

        @Override
        public ResourceLocation getId() {
            return id;
        }

        @Override
        public void addListener(PlayerAdvancements advancements,
                                ICriterionTrigger.Listener<Instance> listener) {
            listeners.computeIfAbsent(advancements, Listeners::new).add(listener);
        }

        @Override
        public void removeListener(PlayerAdvancements advancements,
                                   ICriterionTrigger.Listener<Instance> listener) {
            Listeners playerListeners = listeners.get(advancements);
            if (playerListeners != null) {
                playerListeners.remove(listener);
                if (playerListeners.isEmpty()) {
                    listeners.remove(advancements);
                }
            }
        }

        @Override
        public void removeAllListeners(PlayerAdvancements advancements) {
            listeners.remove(advancements);
        }

        @Override
        public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
            return new Instance(id, JsonUtils.getString(json, "value", null));
        }

        public boolean hasListeners(EntityPlayerMP player) {
            return listeners.containsKey(player.getAdvancements());
        }

        public void trigger(EntityPlayerMP player) {
            trigger(player, null);
        }

        public void trigger(EntityPlayerMP player, String value) {
            Listeners playerListeners = listeners.get(player.getAdvancements());
            if (playerListeners != null) {
                playerListeners.trigger(value);
            }
        }

        public static final class Instance extends AbstractCriterionInstance {
            private final String value;

            private Instance(ResourceLocation id, String value) {
                super(id);
                this.value = value;
            }
        }

        private static final class Listeners {
            private final PlayerAdvancements advancements;
            private final Set<ICriterionTrigger.Listener<Instance>> listeners = Sets.newHashSet();

            private Listeners(PlayerAdvancements advancements) {
                this.advancements = advancements;
            }

            public void add(ICriterionTrigger.Listener<Instance> listener) {
                listeners.add(listener);
            }

            public void remove(ICriterionTrigger.Listener<Instance> listener) {
                listeners.remove(listener);
            }

            public boolean isEmpty() {
                return listeners.isEmpty();
            }

            public void trigger(String value) {
                for (ICriterionTrigger.Listener<Instance> listener
                        : Lists.newArrayList(listeners)) {
                    String expected = listener.getCriterionInstance().value;
                    if (expected == null || expected.equals(value)) {
                        listener.grantCriterion(advancements);
                    }
                }
            }
        }
    }
}
