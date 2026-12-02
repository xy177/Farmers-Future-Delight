package xy177.farmersfuturedelight.common.registry;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.SoundType;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class FFDSounds {
    private static final List<SoundEvent> ALL = new ArrayList<>();

    public static final SoundEvent GLOW_INK_SAC_USE = sound("item.glow_ink_sac.use");
    public static final SoundEvent INK_SAC_USE = sound("item.ink_sac.use");
    public static final SoundEvent DYE_USE = sound("item.dye.use");
    public static final SoundEvent BONE_MEAL_USE = sound("item.bone_meal.use");
    public static final SoundEvent GOLDEN_DANDELION_USE = sound("item.golden_dandelion.use");
    public static final SoundEvent GOLDEN_DANDELION_UNUSE = sound("item.golden_dandelion.unuse");
    public static final SoundEvent IRON_GOLEM_REPAIR = sound("entity.iron_golem.repair");
    public static final SoundEvent IRON_GOLEM_DAMAGE = sound("entity.iron_golem.damage");
    public static final SoundEvent CAT_AMBIENT = sound("entity.cat.ambient");
    public static final SoundEvent CAT_STRAY_AMBIENT = sound("entity.cat.stray_ambient");
    public static final SoundEvent CAT_BEG_FOR_FOOD = sound("entity.cat.beg_for_food");
    public static final SoundEvent CAT_EAT = sound("entity.cat.eat");
    public static final SoundEvent CAT_HISS = sound("entity.cat.hiss");
    public static final SoundEvent CAT_HURT = sound("entity.cat.hurt");
    public static final SoundEvent CAT_DEATH = sound("entity.cat.death");
    public static final SoundEvent CAT_PURR = sound("entity.cat.purr");
    public static final SoundEvent CAT_PURREOW = sound("entity.cat.purreow");
    public static final SoundEvent BABY_CAT_AMBIENT = sound("entity.baby_cat.ambient");
    public static final SoundEvent BABY_CAT_STRAY_AMBIENT = sound("entity.baby_cat.stray_ambient");
    public static final SoundEvent BABY_CAT_BEG_FOR_FOOD = sound("entity.baby_cat.beg_for_food");
    public static final SoundEvent BABY_CAT_EAT = sound("entity.baby_cat.eat");
    public static final SoundEvent BABY_CAT_HISS = sound("entity.baby_cat.hiss");
    public static final SoundEvent BABY_CAT_HURT = sound("entity.baby_cat.hurt");
    public static final SoundEvent BABY_CAT_DEATH = sound("entity.baby_cat.death");
    public static final SoundEvent BABY_CAT_PURR = sound("entity.baby_cat.purr");
    public static final SoundEvent BABY_CAT_PURREOW = sound("entity.baby_cat.purreow");
    private static final java.util.Map<String, SoundEvent> ROYAL_CAT_SOUNDS = royalCatSounds();
    public static final SoundEvent OCELOT_AMBIENT = sound("entity.ocelot.ambient");
    public static final SoundEvent OCELOT_HURT = sound("entity.ocelot.hurt");
    public static final SoundEvent OCELOT_DEATH = sound("entity.ocelot.death");
    public static final SoundEvent CROP_PLANT = sound("item.crop.plant");
    public static final SoundEvent CROP_BREAK = sound("block.crop.break");
    public static final SoundType CROP = new SoundType(1.0F, 1.0F,
            CROP_BREAK, SoundEvents.BLOCK_GRASS_STEP, CROP_PLANT,
            SoundEvents.BLOCK_GRASS_HIT, SoundEvents.BLOCK_GRASS_FALL);
    public static final SoundType HARD_CROP = new SoundType(1.0F, 1.0F,
            SoundEvents.BLOCK_WOOD_BREAK, SoundEvents.BLOCK_WOOD_STEP, CROP_PLANT,
            SoundEvents.BLOCK_WOOD_HIT, SoundEvents.BLOCK_WOOD_FALL);
    public static final SoundEvent VILLAGER_WORK_ARMORER = sound("entity.villager.work_armorer");
    public static final SoundEvent VILLAGER_WORK_BUTCHER = sound("entity.villager.work_butcher");
    public static final SoundEvent VILLAGER_WORK_CARTOGRAPHER = sound("entity.villager.work_cartographer");
    public static final SoundEvent VILLAGER_WORK_CLERIC = sound("entity.villager.work_cleric");
    public static final SoundEvent VILLAGER_WORK_FARMER = sound("entity.villager.work_farmer");
    public static final SoundEvent VILLAGER_WORK_FISHERMAN = sound("entity.villager.work_fisherman");
    public static final SoundEvent VILLAGER_WORK_FLETCHER = sound("entity.villager.work_fletcher");
    public static final SoundEvent VILLAGER_WORK_LEATHERWORKER = sound("entity.villager.work_leatherworker");
    public static final SoundEvent VILLAGER_WORK_LIBRARIAN = sound("entity.villager.work_librarian");
    public static final SoundEvent VILLAGER_WORK_MASON = sound("entity.villager.work_mason");
    public static final SoundEvent VILLAGER_WORK_SHEPHERD = sound("entity.villager.work_shepherd");
    public static final SoundEvent VILLAGER_WORK_TOOLSMITH = sound("entity.villager.work_toolsmith");
    public static final SoundEvent VILLAGER_WORK_WEAPONSMITH = sound("entity.villager.work_weaponsmith");
    public static final SoundEvent WANDERING_TRADER_AMBIENT = sound("entity.wandering_trader.ambient");
    public static final SoundEvent WANDERING_TRADER_TRADE = sound("entity.wandering_trader.trade");
    public static final SoundEvent WANDERING_TRADER_HURT = sound("entity.wandering_trader.hurt");
    public static final SoundEvent WANDERING_TRADER_DEATH = sound("entity.wandering_trader.death");
    public static final SoundEvent WANDERING_TRADER_YES = sound("entity.wandering_trader.yes");
    public static final SoundEvent WANDERING_TRADER_NO = sound("entity.wandering_trader.no");
    public static final SoundEvent WANDERING_TRADER_DRINK_MILK = sound("entity.wandering_trader.drink_milk");
    public static final SoundEvent WANDERING_TRADER_DRINK_POTION = sound("entity.wandering_trader.drink_potion");
    public static final SoundEvent WANDERING_TRADER_DISAPPEARED = sound("entity.wandering_trader.disappeared");
    public static final SoundEvent WANDERING_TRADER_REAPPEARED = sound("entity.wandering_trader.reappeared");
    public static final SoundEvent BARREL_OPEN = sound("block.barrel.open");
    public static final SoundEvent SMOKER_SMOKE = sound("block.smoker.smoke");
    public static final SoundEvent BLAST_FURNACE_FIRE_CRACKLE = sound("block.blastfurnace.fire_crackle");
    public static final SoundEvent CAMPFIRE_CRACKLE = sound("block.campfire.crackle");
    public static final SoundEvent BARREL_CLOSE = sound("block.barrel.close");
    public static final SoundEvent COMPOSTER_FILL = sound("block.composter.fill");
    public static final SoundEvent COMPOSTER_FILL_SUCCESS = sound("block.composter.fill_success");
    public static final SoundEvent COMPOSTER_EMPTY = sound("block.composter.empty");
    public static final SoundEvent COMPOSTER_READY = sound("block.composter.ready");
    public static final SoundEvent STONECUTTER_TAKE_RESULT = sound("ui.stonecutter.take_result");
    public static final SoundEvent GRINDSTONE_USE = sound("block.grindstone.use");
    public static final SoundEvent SMITHING_TABLE_USE = sound("block.smithing_table.use");
    public static final SoundEvent CARTOGRAPHY_TABLE_TAKE_RESULT =
            sound("ui.cartography_table.take_result");
    public static final SoundEvent BELL_USE = sound("block.bell.use");
    public static final SoundEvent LOOM_TAKE_RESULT = sound("ui.loom.take_result");
    public static final SoundEvent LOOM_SELECT_PATTERN = sound("ui.loom.select_pattern");
    public static final SoundEvent BOOK_PAGE_TURN = sound("item.book.page_turn");
    public static final SoundEvent BOOK_PUT = sound("item.book.put");
    public static final SoundEvent WET_SPONGE_DRIES = sound("block.wet_sponge.dries");
    public static final SoundEvent CROSSBOW_LOADING_START = sound("item.crossbow.loading_start");
    public static final SoundEvent CROSSBOW_LOADING_MIDDLE = sound("item.crossbow.loading_middle");
    public static final SoundEvent CROSSBOW_LOADING_END = sound("item.crossbow.loading_end");
    public static final SoundEvent CROSSBOW_SHOOT = sound("item.crossbow.shoot");
    public static final SoundEvent CROSSBOW_HIT = sound("item.crossbow.hit");
    public static final SoundEvent CROSSBOW_QUICK_CHARGE_1 = sound("item.crossbow.quick_charge_1");
    public static final SoundEvent CROSSBOW_QUICK_CHARGE_2 = sound("item.crossbow.quick_charge_2");
    public static final SoundEvent CROSSBOW_QUICK_CHARGE_3 = sound("item.crossbow.quick_charge_3");
    public static final SoundEvent PILLAGER_AMBIENT = sound("entity.pillager.ambient");
    public static final SoundEvent PILLAGER_DEATH = sound("entity.pillager.death");
    public static final SoundEvent PILLAGER_HURT = sound("entity.pillager.hurt");
    public static final SoundEvent RAVAGER_AMBIENT = sound("entity.ravager.ambient");
    public static final SoundEvent RAVAGER_ATTACK = sound("entity.ravager.attack");
    public static final SoundEvent RAVAGER_CELEBRATE = sound("entity.ravager.celebrate");
    public static final SoundEvent RAVAGER_DEATH = sound("entity.ravager.death");
    public static final SoundEvent RAVAGER_HURT = sound("entity.ravager.hurt");
    public static final SoundEvent RAVAGER_ROAR = sound("entity.ravager.roar");
    public static final SoundEvent RAVAGER_STEP = sound("entity.ravager.step");
    public static final SoundEvent RAVAGER_STUNNED = sound("entity.ravager.stunned");
    public static final SoundEvent ALLAY_AMBIENT_WITH_ITEM = sound("entity.allay.ambient_with_item");
    public static final SoundEvent ALLAY_AMBIENT_WITHOUT_ITEM = sound("entity.allay.ambient_without_item");
    public static final SoundEvent ALLAY_DEATH = sound("entity.allay.death");
    public static final SoundEvent ALLAY_HURT = sound("entity.allay.hurt");
    public static final SoundEvent ALLAY_ITEM_GIVEN = sound("entity.allay.item_given");
    public static final SoundEvent ALLAY_ITEM_TAKEN = sound("entity.allay.item_taken");
    public static final SoundEvent ALLAY_ITEM_THROWN = sound("entity.allay.item_thrown");
    public static final SoundEvent NOTE_IRON_XYLOPHONE = sound("block.note_block.iron_xylophone");
    public static final SoundEvent NOTE_COW_BELL = sound("block.note_block.cow_bell");
    public static final SoundEvent NOTE_DIDGERIDOO = sound("block.note_block.didgeridoo");
    public static final SoundEvent NOTE_BIT = sound("block.note_block.bit");
    public static final SoundEvent NOTE_BANJO = sound("block.note_block.banjo");
    public static final SoundEvent NOTE_PLING = sound("block.note_block.pling");
    public static final SoundEvent GLOW_SQUID_AMBIENT = sound("entity.glow_squid.ambient");
    public static final SoundEvent GLOW_SQUID_HURT = sound("entity.glow_squid.hurt");
    public static final SoundEvent GLOW_SQUID_DEATH = sound("entity.glow_squid.death");
    public static final SoundEvent GLOW_SQUID_SQUIRT = sound("entity.glow_squid.squirt");
    public static final SoundEvent SQUID_SQUIRT = sound("entity.squid.squirt");
    public static final SoundEvent PHANTOM_AMBIENT = sound("entity.phantom.ambient");
    public static final SoundEvent PHANTOM_BITE = sound("entity.phantom.bite");
    public static final SoundEvent PHANTOM_DEATH = sound("entity.phantom.death");
    public static final SoundEvent PHANTOM_FLAP = sound("entity.phantom.flap");
    public static final SoundEvent PHANTOM_HURT = sound("entity.phantom.hurt");
    public static final SoundEvent PHANTOM_SWOOP = sound("entity.phantom.swoop");
    public static final SoundEvent MUSIC_DISC_OTHERSIDE = sound("music_disc.otherside");
    public static final SoundEvent MUSIC_DISC_5 = sound("music_disc.5");
    public static final SoundEvent MUSIC_DISC_RELIC = sound("music_disc.relic");
    public static final SoundEvent MUSIC_DISC_PIGSTEP = sound("music_disc.pigstep");
    public static final SoundEvent CAVES_AND_CLIFFS_MUSIC = sound("music.caves_and_cliffs");
    public static final SoundEvent HONEY_BLOCK_BREAK = sound("block.honey_block.break");
    public static final SoundEvent HONEY_BLOCK_STEP = sound("block.honey_block.step");
    public static final SoundEvent HONEY_BLOCK_PLACE = sound("block.honey_block.place");
    public static final SoundEvent HONEY_BLOCK_HIT = sound("block.honey_block.hit");
    public static final SoundEvent HONEY_BLOCK_FALL = sound("block.honey_block.fall");
    public static final SoundEvent HONEY_BLOCK_SLIDE = sound("block.honey_block.slide");
    public static final SoundEvent BIG_DRIPLEAF_TILT_DOWN = sound("block.big_dripleaf.tilt_down");
    public static final SoundEvent BIG_DRIPLEAF_TILT_UP = sound("block.big_dripleaf.tilt_up");
    public static final SoundEvent SWEET_BERRY_BUSH_BREAK = sound("block.sweet_berry_bush.break");
    public static final SoundEvent SWEET_BERRY_BUSH_PLACE = sound("block.sweet_berry_bush.place");
    public static final SoundEvent SWEET_BERRY_BUSH_PICK_BERRIES =
            sound("block.sweet_berry_bush.pick_berries");
    public static final SoundEvent PLAYER_HURT_SWEET_BERRY_BUSH =
            sound("entity.player.hurt_sweet_berry_bush");
    public static final SoundEvent FOX_AGGRO = sound("entity.fox.aggro");
    public static final SoundEvent FOX_AMBIENT = sound("entity.fox.ambient");
    public static final SoundEvent FOX_BITE = sound("entity.fox.bite");
    public static final SoundEvent FOX_DEATH = sound("entity.fox.death");
    public static final SoundEvent FOX_EAT = sound("entity.fox.eat");
    public static final SoundEvent FOX_HURT = sound("entity.fox.hurt");
    public static final SoundEvent FOX_SCREECH = sound("entity.fox.screech");
    public static final SoundEvent FOX_SLEEP = sound("entity.fox.sleep");
    public static final SoundEvent FOX_SNIFF = sound("entity.fox.sniff");
    public static final SoundEvent FOX_SPIT = sound("entity.fox.spit");
    public static final SoundEvent PANDA_AGGRESSIVE_AMBIENT = sound("entity.panda.aggressive_ambient");
    public static final SoundEvent PANDA_AMBIENT = sound("entity.panda.ambient");
    public static final SoundEvent PANDA_BITE = sound("entity.panda.bite");
    public static final SoundEvent PANDA_CANT_BREED = sound("entity.panda.cant_breed");
    public static final SoundEvent PANDA_DEATH = sound("entity.panda.death");
    public static final SoundEvent PANDA_EAT = sound("entity.panda.eat");
    public static final SoundEvent PANDA_HURT = sound("entity.panda.hurt");
    public static final SoundEvent PANDA_PRE_SNEEZE = sound("entity.panda.pre_sneeze");
    public static final SoundEvent PANDA_SNEEZE = sound("entity.panda.sneeze");
    public static final SoundEvent PANDA_STEP = sound("entity.panda.step");
    public static final SoundEvent PANDA_WORRIED_AMBIENT = sound("entity.panda.worried_ambient");
    public static final SoundEvent CAVE_VINES_BREAK = sound("block.cave_vines.break");
    public static final SoundEvent CAVE_VINES_STEP = sound("block.cave_vines.step");
    public static final SoundEvent CAVE_VINES_PLACE = sound("block.cave_vines.place");
    public static final SoundEvent CAVE_VINES_HIT = sound("block.cave_vines.hit");
    public static final SoundEvent CAVE_VINES_FALL = sound("block.cave_vines.fall");
    public static final SoundEvent CAVE_VINES_PICK_BERRIES = sound("block.cave_vines.pick_berries");
    public static final SoundEvent AMETHYST_BLOCK_BREAK = sound("block.amethyst_block.break");
    public static final SoundEvent AMETHYST_BLOCK_STEP = sound("block.amethyst_block.step");
    public static final SoundEvent AMETHYST_BLOCK_PLACE = sound("block.amethyst_block.place");
    public static final SoundEvent AMETHYST_BLOCK_HIT = sound("block.amethyst_block.hit");
    public static final SoundEvent AMETHYST_BLOCK_FALL = sound("block.amethyst_block.fall");
    public static final SoundEvent AMETHYST_BLOCK_CHIME = sound("block.amethyst_block.chime");
    public static final SoundEvent AMETHYST_CLUSTER_BREAK = sound("block.amethyst_cluster.break");
    public static final SoundEvent AMETHYST_CLUSTER_STEP = sound("block.amethyst_cluster.step");
    public static final SoundEvent AMETHYST_CLUSTER_PLACE = sound("block.amethyst_cluster.place");
    public static final SoundEvent AMETHYST_CLUSTER_HIT = sound("block.amethyst_cluster.hit");
    public static final SoundEvent AMETHYST_CLUSTER_FALL = sound("block.amethyst_cluster.fall");
    public static final SoundEvent SMALL_AMETHYST_BUD_BREAK = sound("block.small_amethyst_bud.break");
    public static final SoundEvent SMALL_AMETHYST_BUD_PLACE = sound("block.small_amethyst_bud.place");
    public static final SoundEvent MEDIUM_AMETHYST_BUD_BREAK = sound("block.medium_amethyst_bud.break");
    public static final SoundEvent MEDIUM_AMETHYST_BUD_PLACE = sound("block.medium_amethyst_bud.place");
    public static final SoundEvent LARGE_AMETHYST_BUD_BREAK = sound("block.large_amethyst_bud.break");
    public static final SoundEvent LARGE_AMETHYST_BUD_PLACE = sound("block.large_amethyst_bud.place");
    public static final SoundEvent CALCITE_BREAK = sound("block.calcite.break");
    public static final SoundEvent CALCITE_STEP = sound("block.calcite.step");
    public static final SoundEvent CALCITE_PLACE = sound("block.calcite.place");
    public static final SoundEvent CALCITE_HIT = sound("block.calcite.hit");
    public static final SoundEvent CALCITE_FALL = sound("block.calcite.fall");
    public static final SoundEvent BASALT_BREAK = sound("block.basalt.break");
    public static final SoundEvent BASALT_STEP = sound("block.basalt.step");
    public static final SoundEvent BASALT_PLACE = sound("block.basalt.place");
    public static final SoundEvent BASALT_HIT = sound("block.basalt.hit");
    public static final SoundEvent BASALT_FALL = sound("block.basalt.fall");
    public static final SoundType SWEET_BERRY_BUSH = new SoundType(1.0F, 1.0F,
            SWEET_BERRY_BUSH_BREAK, SoundEvents.BLOCK_GRASS_STEP, SWEET_BERRY_BUSH_PLACE,
            SoundEvents.BLOCK_GRASS_HIT, SoundEvents.BLOCK_GRASS_FALL);
    public static final SoundType CAVE_VINES = new SoundType(1.0F, 1.0F,
            CAVE_VINES_BREAK, CAVE_VINES_STEP, CAVE_VINES_PLACE, CAVE_VINES_HIT, CAVE_VINES_FALL);
    public static final SoundEvent BEE_AMBIENT = sound("entity.bee.ambient");
    public static final SoundEvent BEE_AGGRESSIVE = sound("entity.bee.aggressive");
    public static final SoundEvent BEE_LOOP = sound("entity.bee.loop");
    public static final SoundEvent BEE_LOOP_AGGRESSIVE = sound("entity.bee.loop_aggressive");
    public static final SoundEvent BEE_HURT = sound("entity.bee.hurt");
    public static final SoundEvent BEE_DEATH = sound("entity.bee.death");
    public static final SoundEvent BEE_POLLINATE = sound("entity.bee.pollinate");
    public static final SoundEvent BEE_STING = sound("entity.bee.sting");
    public static final SoundEvent BEE_ENTER_HIVE = sound("block.beehive.enter");
    public static final SoundEvent BEE_EXIT_HIVE = sound("block.beehive.exit");
    public static final SoundEvent BEEHIVE_WORK = sound("block.beehive.work");
    public static final SoundEvent BEEHIVE_SHEAR = sound("block.beehive.shear");
    public static final SoundEvent BEEHIVE_DRIP = sound("block.beehive.drip");
    public static final SoundEvent HONEY_BOTTLE_DRINK = sound("item.honey_bottle.drink");
    public static final SoundType CORAL = blockSoundType("coral_block");
    public static final SoundType WET_GRASS = blockSoundType("wet_grass");
    public static final SoundEvent TURTLE_AMBIENT = sound("entity.turtle.ambient_land");
    public static final SoundEvent TURTLE_HURT = sound("entity.turtle.hurt");
    public static final SoundEvent TURTLE_BABY_HURT = sound("entity.turtle.hurt_baby");
    public static final SoundEvent TURTLE_DEATH = sound("entity.turtle.death");
    public static final SoundEvent TURTLE_BABY_DEATH = sound("entity.turtle.death_baby");
    public static final SoundEvent TURTLE_STEP = sound("entity.turtle.shamble");
    public static final SoundEvent TURTLE_BABY_STEP = sound("entity.turtle.shamble_baby");
    public static final SoundEvent TURTLE_SWIM = sound("entity.turtle.swim");
    public static final SoundEvent TURTLE_LAY_EGG = sound("entity.turtle.lay_egg");
    public static final SoundEvent TURTLE_EGG_CRACK = sound("entity.turtle.egg_crack");
    public static final SoundEvent TURTLE_EGG_BREAK = sound("entity.turtle.egg_break");
    public static final SoundEvent TURTLE_EGG_HATCH = sound("entity.turtle.egg_hatch");
    public static final SoundEvent ZOMBIE_DESTROY_EGG = sound("entity.zombie.destroy_egg");
    public static final SoundEvent TURTLE_ARMOR_EQUIP = sound("item.armor.equip_turtle");
    public static final SoundEvent NETHERITE_ARMOR_EQUIP = sound("item.armor.equip_netherite");
    public static final SoundEvent ANCIENT_DEBRIS_BREAK = sound("block.ancient_debris.break");
    public static final SoundEvent HORSE_ARMOR = sound("entity.horse.armor");
    public static final SoundEvent HORSE_SADDLE = sound("entity.horse.saddle");
    public static final SoundEvent HORSE_EAT = sound("entity.horse.eat");
    public static final SoundEvent HORSE_AMBIENT = sound("entity.horse.ambient");
    public static final SoundEvent HORSE_ANGRY = sound("entity.horse.angry");
    public static final SoundEvent HORSE_BREATHE = sound("entity.horse.breathe");
    public static final SoundEvent HORSE_DEATH = sound("entity.horse.death");
    public static final SoundEvent HORSE_GALLOP = sound("entity.horse.gallop");
    public static final SoundEvent HORSE_HURT = sound("entity.horse.hurt");
    public static final SoundEvent HORSE_JUMP = sound("entity.horse.jump");
    public static final SoundEvent HORSE_LAND = sound("entity.horse.land");
    public static final SoundEvent HORSE_STEP = sound("entity.horse.step");
    public static final SoundEvent HORSE_STEP_WOOD = sound("entity.horse.step_wood");
    public static final SoundEvent HORSE_ARMOR_UNEQUIP = sound("item.horse_armor.unequip");
    public static final SoundEvent BABY_HORSE_AMBIENT = sound("entity.baby_horse.ambient");
    public static final SoundEvent BABY_HORSE_ANGRY = sound("entity.baby_horse.angry");
    public static final SoundEvent BABY_HORSE_BREATHE = sound("entity.baby_horse.breathe");
    public static final SoundEvent BABY_HORSE_DEATH = sound("entity.baby_horse.death");
    public static final SoundEvent BABY_HORSE_EAT = sound("entity.baby_horse.eat");
    public static final SoundEvent BABY_HORSE_HURT = sound("entity.baby_horse.hurt");
    public static final SoundEvent BABY_HORSE_LAND = sound("entity.baby_horse.land");
    public static final SoundEvent BABY_HORSE_STEP = sound("entity.baby_horse.step");
    public static final SoundEvent SKELETON_HORSE_AMBIENT_WATER = sound("entity.skeleton_horse.ambient_water");
    public static final SoundEvent SKELETON_HORSE_AMBIENT = sound("entity.skeleton_horse.ambient");
    public static final SoundEvent SKELETON_HORSE_DEATH = sound("entity.skeleton_horse.death");
    public static final SoundEvent SKELETON_HORSE_HURT = sound("entity.skeleton_horse.hurt");
    public static final SoundEvent SKELETON_HORSE_GALLOP_WATER = sound("entity.skeleton_horse.gallop_water");
    public static final SoundEvent SKELETON_HORSE_JUMP_WATER = sound("entity.skeleton_horse.jump_water");
    public static final SoundEvent SKELETON_HORSE_STEP_WATER = sound("entity.skeleton_horse.step_water");
    public static final SoundEvent SKELETON_HORSE_SWIM = sound("entity.skeleton_horse.swim");
    public static final SoundEvent ZOMBIE_HORSE_EAT = sound("entity.zombie_horse.eat");
    public static final SoundEvent ZOMBIE_HORSE_ANGRY = sound("entity.zombie_horse.angry");
    public static final SoundEvent ZOMBIE_HORSE_AMBIENT = sound("entity.zombie_horse.ambient");
    public static final SoundEvent ZOMBIE_HORSE_DEATH = sound("entity.zombie_horse.death");
    public static final SoundEvent ZOMBIE_HORSE_HURT = sound("entity.zombie_horse.hurt");
    public static final SoundEvent ANCIENT_DEBRIS_STEP = sound("block.ancient_debris.step");
    public static final SoundEvent ANCIENT_DEBRIS_PLACE = sound("block.ancient_debris.place");
    public static final SoundEvent ANCIENT_DEBRIS_HIT = sound("block.ancient_debris.hit");
    public static final SoundEvent ANCIENT_DEBRIS_FALL = sound("block.ancient_debris.fall");
    public static final SoundType ANCIENT_DEBRIS = new SoundType(1.0F, 1.0F,
            ANCIENT_DEBRIS_BREAK, ANCIENT_DEBRIS_STEP, ANCIENT_DEBRIS_PLACE,
            ANCIENT_DEBRIS_HIT, ANCIENT_DEBRIS_FALL);
    public static final SoundEvent AXOLOTL_ATTACK = sound("entity.axolotl.attack");
    public static final SoundEvent AXOLOTL_DEATH = sound("entity.axolotl.death");
    public static final SoundEvent AXOLOTL_HURT = sound("entity.axolotl.hurt");
    public static final SoundEvent AXOLOTL_IDLE_AIR = sound("entity.axolotl.idle_air");
    public static final SoundEvent AXOLOTL_IDLE_WATER = sound("entity.axolotl.idle_water");
    public static final SoundEvent AXOLOTL_SPLASH = sound("entity.axolotl.splash");
    public static final SoundEvent AXOLOTL_SWIM = sound("entity.axolotl.swim");
    public static final SoundEvent BUCKET_FILL_AXOLOTL = sound("item.bucket.fill_axolotl");
    public static final SoundEvent BUCKET_EMPTY_AXOLOTL = sound("item.bucket.empty_axolotl");
    public static final SoundEvent BUCKET_FILL_FISH = sound("item.bucket.fill_fish");
    public static final SoundEvent BUCKET_EMPTY_FISH = sound("item.bucket.empty_fish");
    public static final SoundEvent BUCKET_FILL_TADPOLE = sound("item.bucket.fill_tadpole");
    public static final SoundEvent BUCKET_EMPTY_TADPOLE = sound("item.bucket.empty_tadpole");
    public static final SoundEvent FROG_AMBIENT = sound("entity.frog.ambient");
    public static final SoundEvent FROG_DEATH = sound("entity.frog.death");
    public static final SoundEvent FROG_EAT = sound("entity.frog.eat");
    public static final SoundEvent FROG_HURT = sound("entity.frog.hurt");
    public static final SoundEvent FROG_LAY_SPAWN = sound("entity.frog.lay_spawn");
    public static final SoundEvent FROG_LONG_JUMP = sound("entity.frog.long_jump");
    public static final SoundEvent FROG_STEP = sound("entity.frog.step");
    public static final SoundEvent FROG_TONGUE = sound("entity.frog.tongue");
    public static final SoundEvent TADPOLE_DEATH = sound("entity.tadpole.death");
    public static final SoundEvent TADPOLE_FLOP = sound("entity.tadpole.flop");
    public static final SoundEvent TADPOLE_GROW_UP = sound("entity.tadpole.grow_up");
    public static final SoundEvent TADPOLE_HURT = sound("entity.tadpole.hurt");
    public static final SoundEvent COD_AMBIENT = sound("entity.cod.ambient");
    public static final SoundEvent COD_DEATH = sound("entity.cod.death");
    public static final SoundEvent COD_FLOP = sound("entity.cod.flop");
    public static final SoundEvent COD_HURT = sound("entity.cod.hurt");
    public static final SoundEvent FISH_SWIM = sound("entity.fish.swim");
    public static final SoundEvent SALMON_AMBIENT = sound("entity.salmon.ambient");
    public static final SoundEvent SALMON_DEATH = sound("entity.salmon.death");
    public static final SoundEvent SALMON_FLOP = sound("entity.salmon.flop");
    public static final SoundEvent SALMON_HURT = sound("entity.salmon.hurt");
    public static final SoundEvent PUFFERFISH_AMBIENT = sound("entity.puffer_fish.ambient");
    public static final SoundEvent PUFFERFISH_BLOW_OUT = sound("entity.puffer_fish.blow_out");
    public static final SoundEvent PUFFERFISH_BLOW_UP = sound("entity.puffer_fish.blow_up");
    public static final SoundEvent PUFFERFISH_DEATH = sound("entity.puffer_fish.death");
    public static final SoundEvent PUFFERFISH_FLOP = sound("entity.puffer_fish.flop");
    public static final SoundEvent PUFFERFISH_HURT = sound("entity.puffer_fish.hurt");
    public static final SoundEvent PUFFERFISH_STING = sound("entity.puffer_fish.sting");
    public static final SoundEvent TROPICAL_FISH_AMBIENT = sound("entity.tropical_fish.ambient");
    public static final SoundEvent TROPICAL_FISH_DEATH = sound("entity.tropical_fish.death");
    public static final SoundEvent TROPICAL_FISH_FLOP = sound("entity.tropical_fish.flop");
    public static final SoundEvent TROPICAL_FISH_HURT = sound("entity.tropical_fish.hurt");
    public static final SoundEvent DOLPHIN_AMBIENT = sound("entity.dolphin.ambient");
    public static final SoundEvent DOLPHIN_AMBIENT_WATER = sound("entity.dolphin.ambient_water");
    public static final SoundEvent DOLPHIN_ATTACK = sound("entity.dolphin.attack");
    public static final SoundEvent DOLPHIN_DEATH = sound("entity.dolphin.death");
    public static final SoundEvent DOLPHIN_EAT = sound("entity.dolphin.eat");
    public static final SoundEvent DOLPHIN_HURT = sound("entity.dolphin.hurt");
    public static final SoundEvent DOLPHIN_JUMP = sound("entity.dolphin.jump");
    public static final SoundEvent DOLPHIN_PLAY = sound("entity.dolphin.play");
    public static final SoundEvent DOLPHIN_SPLASH = sound("entity.dolphin.splash");
    public static final SoundEvent DOLPHIN_SWIM = sound("entity.dolphin.swim");
    public static final SoundEvent DROWNED_AMBIENT = sound("entity.drowned.ambient");
    public static final SoundEvent DROWNED_AMBIENT_WATER = sound("entity.drowned.ambient_water");
    public static final SoundEvent DROWNED_DEATH = sound("entity.drowned.death");
    public static final SoundEvent DROWNED_DEATH_WATER = sound("entity.drowned.death_water");
    public static final SoundEvent DROWNED_HURT = sound("entity.drowned.hurt");
    public static final SoundEvent DROWNED_HURT_WATER = sound("entity.drowned.hurt_water");
    public static final SoundEvent DROWNED_SHOOT = sound("entity.drowned.shoot");
    public static final SoundEvent DROWNED_STEP = sound("entity.drowned.step");
    public static final SoundEvent DROWNED_SWIM = sound("entity.drowned.swim");
    public static final SoundEvent PLAYER_SWIM = sound("entity.player.swim");
    public static final SoundEvent PLAYER_SPLASH = sound("entity.player.splash");
    public static final SoundEvent PLAYER_SPLASH_HIGH_SPEED = sound("entity.player.splash.high_speed");
    public static final SoundEvent UNDERWATER_ENTER = sound("ambient.underwater.enter");
    public static final SoundEvent UNDERWATER_EXIT = sound("ambient.underwater.exit");
    public static final SoundEvent UNDERWATER_LOOP = sound("ambient.underwater.loop");
    public static final SoundEvent UNDERWATER_ADDITIONS = sound("ambient.underwater.loop.additions");
    public static final SoundEvent UNDERWATER_ADDITIONS_RARE =
            sound("ambient.underwater.loop.additions.rare");
    public static final SoundEvent UNDERWATER_ADDITIONS_ULTRA_RARE =
            sound("ambient.underwater.loop.additions.ultra_rare");
    public static final SoundEvent ZOMBIE_CONVERTED_TO_DROWNED =
            sound("entity.zombie.converted_to_drowned");
    public static final SoundEvent TRIDENT_THROW = sound("item.trident.throw");
    public static final SoundEvent TRIDENT_HIT = sound("item.trident.hit");
    public static final SoundEvent TRIDENT_HIT_GROUND = sound("item.trident.hit_ground");
    public static final SoundEvent TRIDENT_RETURN = sound("item.trident.return");
    public static final SoundEvent TRIDENT_RIPTIDE_1 = sound("item.trident.riptide_1");
    public static final SoundEvent TRIDENT_RIPTIDE_2 = sound("item.trident.riptide_2");
    public static final SoundEvent TRIDENT_RIPTIDE_3 = sound("item.trident.riptide_3");
    public static final SoundEvent TRIDENT_THUNDER = sound("item.trident.thunder");
    public static final SoundEvent MOOSHROOM_CONVERT = sound("entity.mooshroom.convert");
    public static final SoundEvent MOOSHROOM_EAT = sound("entity.mooshroom.eat");
    public static final SoundEvent MOOSHROOM_SUSPICIOUS_MILK =
            sound("entity.mooshroom.suspicious_milk");
    public static final SoundEvent GOAT_AMBIENT = sound("entity.goat.ambient");
    public static final SoundEvent GOAT_DEATH = sound("entity.goat.death");
    public static final SoundEvent GOAT_EAT = sound("entity.goat.eat");
    public static final SoundEvent GOAT_HORN_BREAK = sound("entity.goat.horn_break");
    public static final SoundEvent GOAT_HURT = sound("entity.goat.hurt");
    public static final SoundEvent GOAT_LONG_JUMP = sound("entity.goat.long_jump");
    public static final SoundEvent GOAT_MILK = sound("entity.goat.milk");
    public static final SoundEvent GOAT_PREPARE_RAM = sound("entity.goat.prepare_ram");
    public static final SoundEvent GOAT_RAM_IMPACT = sound("entity.goat.ram_impact");
    public static final SoundEvent GOAT_SCREAMING_AMBIENT = sound("entity.goat.screaming.ambient");
    public static final SoundEvent GOAT_SCREAMING_DEATH = sound("entity.goat.screaming.death");
    public static final SoundEvent GOAT_SCREAMING_EAT = sound("entity.goat.screaming.eat");
    public static final SoundEvent GOAT_SCREAMING_HURT = sound("entity.goat.screaming.hurt");
    public static final SoundEvent GOAT_SCREAMING_LONG_JUMP = sound("entity.goat.screaming.long_jump");
    public static final SoundEvent GOAT_SCREAMING_MILK = sound("entity.goat.screaming.milk");
    public static final SoundEvent GOAT_SCREAMING_PREPARE_RAM = sound("entity.goat.screaming.prepare_ram");
    public static final SoundEvent GOAT_SCREAMING_RAM_IMPACT = sound("entity.goat.screaming.ram_impact");
    public static final SoundEvent GOAT_STEP = sound("entity.goat.step");
    public static final SoundEvent[] GOAT_HORN_SOUNDS = {
            sound("item.goat_horn.sound.0"),
            sound("item.goat_horn.sound.1"),
            sound("item.goat_horn.sound.2"),
            sound("item.goat_horn.sound.3"),
            sound("item.goat_horn.sound.4"),
            sound("item.goat_horn.sound.5"),
            sound("item.goat_horn.sound.6"),
            sound("item.goat_horn.sound.7")
    };
    public static final SoundType GILDED_BLACKSTONE = blockSoundType("gilded_blackstone");
    public static final SoundType NETHERITE_BLOCK = blockSoundType("netherite_block");
    public static final SoundType NETHERRACK = blockSoundType("netherrack");
    public static final SoundType NETHER_ORE = blockSoundType("nether_ore");
    public static final SoundType SOUL_SAND = blockSoundType("soul_sand");
    public static final SoundEvent NETHER_WART_BREAK = sound("block.nether_wart.break");
    public static final SoundEvent NETHER_WART_PLANTED = sound("item.nether_wart.plant");
    public static final SoundType NETHER_WART = new SoundType(1.0F, 1.0F, NETHER_WART_BREAK,
            SoundEvents.BLOCK_STONE_STEP, NETHER_WART_PLANTED,
            SoundEvents.BLOCK_STONE_HIT, SoundEvents.BLOCK_STONE_FALL);
    public static final SoundType NETHER_BRICKS = blockSoundType("nether_bricks");
    public static final SoundType LODESTONE = blockSoundType("lodestone");
    public static final SoundEvent LODESTONE_COMPASS_LOCK = sound("item.lodestone_compass.lock");
    public static final SoundEvent RESPAWN_ANCHOR_CHARGE = sound("block.respawn_anchor.charge");
    public static final SoundEvent RESPAWN_ANCHOR_SET_SPAWN = sound("block.respawn_anchor.set_spawn");
    public static final SoundEvent RESPAWN_ANCHOR_DEPLETE = sound("block.respawn_anchor.deplete");
    public static final SoundEvent RESPAWN_ANCHOR_AMBIENT = sound("block.respawn_anchor.ambient");
    public static final SoundType AZALEA = blockSoundType("azalea");
    public static final SoundType FLOWERING_AZALEA = blockSoundType("flowering_azalea");
    public static final SoundType AZALEA_LEAVES = blockSoundType("azalea_leaves");
    public static final SoundType MOSS = blockSoundType("moss");
    public static final SoundType MOSS_CARPET = blockSoundType("moss_carpet");
    public static final SoundType BIG_DRIPLEAF = blockSoundType("big_dripleaf");
    public static final SoundType SMALL_DRIPLEAF = blockSoundType("small_dripleaf");
    public static final SoundType ROOTED_DIRT = blockSoundType("rooted_dirt");
    public static final SoundType HANGING_ROOTS = blockSoundType("hanging_roots");
    public static final SoundType SPORE_BLOSSOM = blockSoundType("spore_blossom");
    public static final SoundType AMETHYST = new SoundType(1.0F, 1.0F,
            AMETHYST_BLOCK_BREAK, AMETHYST_BLOCK_STEP, AMETHYST_BLOCK_PLACE,
            AMETHYST_BLOCK_HIT, AMETHYST_BLOCK_FALL);
    public static final SoundType AMETHYST_CLUSTER = new SoundType(1.0F, 1.0F,
            AMETHYST_CLUSTER_BREAK, AMETHYST_CLUSTER_STEP, AMETHYST_CLUSTER_PLACE,
            AMETHYST_CLUSTER_HIT, AMETHYST_CLUSTER_FALL);
    public static final SoundType SMALL_AMETHYST_BUD = new SoundType(1.0F, 1.0F,
            SMALL_AMETHYST_BUD_BREAK, AMETHYST_CLUSTER_STEP, SMALL_AMETHYST_BUD_PLACE,
            AMETHYST_CLUSTER_HIT, AMETHYST_CLUSTER_FALL);
    public static final SoundType MEDIUM_AMETHYST_BUD = new SoundType(1.0F, 1.0F,
            MEDIUM_AMETHYST_BUD_BREAK, AMETHYST_CLUSTER_STEP, MEDIUM_AMETHYST_BUD_PLACE,
            AMETHYST_CLUSTER_HIT, AMETHYST_CLUSTER_FALL);
    public static final SoundType LARGE_AMETHYST_BUD = new SoundType(1.0F, 1.0F,
            LARGE_AMETHYST_BUD_BREAK, AMETHYST_CLUSTER_STEP, LARGE_AMETHYST_BUD_PLACE,
            AMETHYST_CLUSTER_HIT, AMETHYST_CLUSTER_FALL);
    public static final SoundType CALCITE = new SoundType(1.0F, 1.0F,
            CALCITE_BREAK, CALCITE_STEP, CALCITE_PLACE, CALCITE_HIT, CALCITE_FALL);
    public static final SoundType BASALT = new SoundType(1.0F, 1.0F,
            BASALT_BREAK, BASALT_STEP, BASALT_PLACE, BASALT_HIT, BASALT_FALL);
    public static final SoundType DEEPSLATE = blockSoundType("deepslate");
    public static final SoundType DEEPSLATE_BRICKS = blockSoundType("deepslate_bricks");
    public static final SoundType CHISELED_SOULSHALE = blockSoundType("chiseled_soulshale");
    public static final SoundType TUFF = blockSoundType("tuff");
    public static final SoundType COPPER = blockSoundType("copper");
    public static final SoundType NYLIUM = blockSoundType("nylium");
    public static final SoundType FUNGUS = blockSoundType("fungus");
    public static final SoundType ROOTS = blockSoundType("roots");
    public static final SoundType NETHER_SPROUTS = blockSoundType("nether_sprouts");
    public static final SoundType WEEPING_VINES = blockSoundType("weeping_vines");
    public static final SoundType TWISTING_VINES = new SoundType(1.0F, 0.5F,
            WEEPING_VINES.getBreakSound(), WEEPING_VINES.getStepSound(),
            WEEPING_VINES.getPlaceSound(), WEEPING_VINES.getHitSound(),
            WEEPING_VINES.getFallSound());
    public static final SoundType STEM = blockSoundType("stem");
    public static final SoundType WART_BLOCK = blockSoundType("wart_block");
    public static final SoundType SHROOMLIGHT = blockSoundType("shroomlight");
    public static final SoundType NETHER_WOOD = blockSoundType("nether_wood");
    public static final SoundType CHERRY_WOOD = blockSoundType("cherry_wood");
    public static final SoundType BAMBOO_WOOD = blockSoundType("bamboo_wood");
    public static final SoundEvent BAMBOO_WOOD_BUTTON_CLICK_ON = sound("block.bamboo_wood_button.click_on");
    public static final SoundEvent BAMBOO_WOOD_BUTTON_CLICK_OFF = sound("block.bamboo_wood_button.click_off");
    public static final SoundEvent BAMBOO_WOOD_PRESSURE_PLATE_CLICK_ON = sound("block.bamboo_wood_pressure_plate.click_on");
    public static final SoundEvent BAMBOO_WOOD_PRESSURE_PLATE_CLICK_OFF = sound("block.bamboo_wood_pressure_plate.click_off");
    public static final SoundEvent BAMBOO_WOOD_DOOR_OPEN = sound("block.bamboo_wood_door.open");
    public static final SoundEvent BAMBOO_WOOD_DOOR_CLOSE = sound("block.bamboo_wood_door.close");
    public static final SoundEvent BAMBOO_WOOD_FENCE_GATE_OPEN = sound("block.bamboo_wood_fence_gate.open");
    public static final SoundEvent BAMBOO_WOOD_FENCE_GATE_CLOSE = sound("block.bamboo_wood_fence_gate.close");
    public static final SoundEvent BAMBOO_WOOD_TRAPDOOR_OPEN = sound("block.bamboo_wood_trapdoor.open");
    public static final SoundEvent BAMBOO_WOOD_TRAPDOOR_CLOSE = sound("block.bamboo_wood_trapdoor.close");
    public static final SoundType MANGROVE_ROOTS = blockSoundType("mangrove_roots");
    public static final SoundType MUDDY_MANGROVE_ROOTS = blockSoundType("muddy_mangrove_roots");
    public static final SoundType CHERRY_LEAVES = blockSoundType("cherry_leaves");
    public static final SoundType FROGLIGHT = blockSoundType("froglight");
    public static final SoundType FROGSPAWN = blockSoundType("frogspawn");
    public static final SoundEvent FROGSPAWN_HATCH = sound("block.frogspawn.hatch");
    public static final SoundType SCULK = blockSoundType("sculk");
    public static final SoundType SCULK_CATALYST = blockSoundType("sculk_catalyst");
    public static final SoundType SCULK_VEIN = blockSoundType("sculk_vein");
    public static final SoundEvent SCULK_BLOOM = sound("block.sculk_catalyst.bloom");
    public static final SoundEvent SCULK_CHARGE = sound("block.sculk.charge");
    public static final SoundEvent SCULK_SPREAD = sound("block.sculk.spread");
    public static final SoundType SCULK_SENSOR = blockSoundType("sculk_sensor");
    public static final SoundEvent SCULK_SENSOR_CLICKING = sound("block.sculk_sensor.clicking");
    public static final SoundEvent SCULK_SENSOR_CLICKING_STOP = sound("block.sculk_sensor.clicking_stop");
    public static final SoundType SCULK_SHRIEKER = blockSoundType("sculk_shrieker");
    public static final SoundType SUSPICIOUS_SAND = blockSoundType("suspicious_sand");
    public static final SoundType SUSPICIOUS_GRAVEL = blockSoundType("suspicious_gravel");
    public static final SoundType DECORATED_POT = blockSoundType("decorated_pot");
    public static final SoundType CHISELED_BOOKSHELF = blockSoundType("chiseled_bookshelf");
    public static final SoundEvent BOOKSHELF_INSERT = sound("block.chiseled_bookshelf.insert");
    public static final SoundEvent BOOKSHELF_INSERT_ENCHANTED = sound("block.chiseled_bookshelf.insert.enchanted");
    public static final SoundEvent BOOKSHELF_PICKUP = sound("block.chiseled_bookshelf.pickup");
    public static final SoundEvent BOOKSHELF_PICKUP_ENCHANTED = sound("block.chiseled_bookshelf.pickup.enchanted");
    public static final SoundType HANGING_SIGN = blockSoundType("hanging_sign");
    public static final SoundType NETHER_WOOD_HANGING_SIGN = blockSoundType("nether_wood_hanging_sign");
    public static final SoundType CHERRY_WOOD_HANGING_SIGN = blockSoundType("cherry_wood_hanging_sign");
    public static final SoundType BAMBOO_WOOD_HANGING_SIGN = blockSoundType("bamboo_wood_hanging_sign");
    public static final SoundEvent SIGN_WAXED_INTERACT_FAIL = sound("block.hanging_sign.waxed_interact_fail");
    public static final SoundEvent NOTE_IMITATE_SKELETON = sound("block.note_block.imitate.skeleton");
    public static final SoundEvent NOTE_IMITATE_WITHER_SKELETON = sound("block.note_block.imitate.wither_skeleton");
    public static final SoundEvent NOTE_IMITATE_ZOMBIE = sound("block.note_block.imitate.zombie");
    public static final SoundEvent NOTE_IMITATE_CREEPER = sound("block.note_block.imitate.creeper");
    public static final SoundEvent NOTE_IMITATE_DRAGON = sound("block.note_block.imitate.ender_dragon");
    public static final SoundEvent NOTE_IMITATE_PIGLIN = sound("block.note_block.imitate.piglin");
    public static final SoundEvent CAMEL_AMBIENT = sound("entity.camel.ambient");
    public static final SoundEvent CAMEL_HURT = sound("entity.camel.hurt");
    public static final SoundEvent CAMEL_DEATH = sound("entity.camel.death");
    public static final SoundEvent CAMEL_EAT = sound("entity.camel.eat");
    public static final SoundEvent CAMEL_STEP = sound("entity.camel.step");
    public static final SoundEvent CAMEL_STEP_SAND = sound("entity.camel.step_sand");
    public static final SoundEvent CAMEL_SADDLE = sound("entity.camel.saddle");
    public static final SoundEvent CAMEL_SIT = sound("entity.camel.sit");
    public static final SoundEvent CAMEL_STAND = sound("entity.camel.stand");
    public static final SoundEvent CAMEL_DASH = sound("entity.camel.dash");
    public static final SoundEvent CAMEL_DASH_READY = sound("entity.camel.dash_ready");
    public static final SoundEvent DECORATED_POT_INSERT = sound("block.decorated_pot.insert");
    public static final SoundEvent DECORATED_POT_INSERT_FAIL = sound("block.decorated_pot.insert_fail");
    public static final SoundEvent DECORATED_POT_SHATTER = sound("block.decorated_pot.shatter");
    public static final SoundEvent SNIFFER_IDLE = sound("entity.sniffer.idle");
    public static final SoundEvent SNIFFER_HURT = sound("entity.sniffer.hurt");
    public static final SoundEvent SNIFFER_DEATH = sound("entity.sniffer.death");
    public static final SoundEvent SNIFFER_STEP = sound("entity.sniffer.step");
    public static final SoundEvent SNIFFER_EAT = sound("entity.sniffer.eat");
    public static final SoundEvent SNIFFER_SCENTING = sound("entity.sniffer.scenting");
    public static final SoundEvent SNIFFER_SNIFFING = sound("entity.sniffer.sniffing");
    public static final SoundEvent SNIFFER_SEARCHING = sound("entity.sniffer.searching");
    public static final SoundEvent SNIFFER_DIGGING = sound("entity.sniffer.digging");
    public static final SoundEvent SNIFFER_DIGGING_STOP = sound("entity.sniffer.digging_stop");
    public static final SoundEvent SNIFFER_DROP_SEED = sound("entity.sniffer.drop_seed");
    public static final SoundEvent SNIFFER_HAPPY = sound("entity.sniffer.happy");
    public static final SoundEvent SNIFFER_EGG_PLOP = sound("block.sniffer_egg.plop");
    public static final SoundEvent SNIFFER_EGG_CRACK = sound("block.sniffer_egg.crack");
    public static final SoundEvent SNIFFER_EGG_HATCH = sound("block.sniffer_egg.hatch");
    public static final SoundEvent BUNDLE_INSERT = sound("item.bundle.insert");
    public static final SoundEvent BUNDLE_INSERT_FAIL = sound("item.bundle.insert_fail");
    public static final SoundEvent BUNDLE_REMOVE_ONE = sound("item.bundle.remove_one");
    public static final SoundEvent BUNDLE_DROP_CONTENTS = sound("item.bundle.drop_contents");
    public static final SoundEvent BRUSH_GENERIC = sound("item.brush.brushing.generic");
    public static final SoundEvent BRUSH_SAND = sound("item.brush.brushing.sand");
    public static final SoundEvent BRUSH_GRAVEL = sound("item.brush.brushing.gravel");
    public static final SoundEvent BRUSH_SAND_COMPLETE = sound("item.brush.brushing.sand.complete");
    public static final SoundEvent BRUSH_GRAVEL_COMPLETE = sound("item.brush.brushing.gravel.complete");
    public static final SoundEvent SCULK_SHRIEK = sound("block.sculk_shrieker.shriek");
    public static final SoundEvent WARDEN_NEARBY_CLOSE = sound("entity.warden.nearby_close");
    public static final SoundEvent WARDEN_NEARBY_CLOSER = sound("entity.warden.nearby_closer");
    public static final SoundEvent WARDEN_NEARBY_CLOSEST = sound("entity.warden.nearby_closest");
    public static final SoundEvent WARDEN_AMBIENT = sound("entity.warden.ambient");
    public static final SoundEvent WARDEN_AGITATED = sound("entity.warden.agitated");
    public static final SoundEvent WARDEN_ANGRY = sound("entity.warden.angry");
    public static final SoundEvent WARDEN_ATTACK = sound("entity.warden.attack_impact");
    public static final SoundEvent WARDEN_DEATH = sound("entity.warden.death");
    public static final SoundEvent WARDEN_DIG = sound("entity.warden.dig");
    public static final SoundEvent WARDEN_EMERGE = sound("entity.warden.emerge");
    public static final SoundEvent WARDEN_HEARTBEAT = sound("entity.warden.heartbeat");
    public static final SoundEvent WARDEN_HURT = sound("entity.warden.hurt");
    public static final SoundEvent WARDEN_LISTENING = sound("entity.warden.listening");
    public static final SoundEvent WARDEN_LISTENING_ANGRY = sound("entity.warden.listening_angry");
    public static final SoundEvent WARDEN_ROAR = sound("entity.warden.roar");
    public static final SoundEvent WARDEN_SNIFF = sound("entity.warden.sniff");
    public static final SoundEvent WARDEN_SONIC_BOOM = sound("entity.warden.sonic_boom");
    public static final SoundEvent WARDEN_SONIC_CHARGE = sound("entity.warden.sonic_charge");
    public static final SoundEvent WARDEN_STEP = sound("entity.warden.step");
    public static final SoundEvent WARDEN_TENDRIL_CLICKS = sound("entity.warden.tendril_clicks");
    public static final SoundEvent AMETHYST_RESONATE = sound("block.amethyst_block.resonate");
    public static final SoundEvent CHERRY_WOOD_BUTTON_CLICK_ON = sound("block.cherry_wood_button.click_on");
    public static final SoundEvent CHERRY_WOOD_BUTTON_CLICK_OFF = sound("block.cherry_wood_button.click_off");
    public static final SoundEvent CHERRY_WOOD_DOOR_OPEN = sound("block.cherry_wood_door.open");
    public static final SoundEvent CHERRY_WOOD_DOOR_CLOSE = sound("block.cherry_wood_door.close");
    public static final SoundEvent CHERRY_WOOD_FENCE_GATE_OPEN = sound("block.cherry_wood_fence_gate.open");
    public static final SoundEvent CHERRY_WOOD_FENCE_GATE_CLOSE = sound("block.cherry_wood_fence_gate.close");
    public static final SoundEvent CHERRY_WOOD_TRAPDOOR_OPEN = sound("block.cherry_wood_trapdoor.open");
    public static final SoundEvent CHERRY_WOOD_TRAPDOOR_CLOSE = sound("block.cherry_wood_trapdoor.close");
    public static final SoundEvent NETHER_WOOD_BUTTON_CLICK_OFF =
            sound("block.nether_wood_button.click_off");
    public static final SoundEvent NETHER_WOOD_BUTTON_CLICK_ON =
            sound("block.nether_wood_button.click_on");
    public static final SoundEvent NETHER_WOOD_DOOR_CLOSE = sound("block.nether_wood_door.close");
    public static final SoundEvent NETHER_WOOD_DOOR_OPEN = sound("block.nether_wood_door.open");
    public static final SoundEvent NETHER_WOOD_FENCE_GATE_CLOSE =
            sound("block.nether_wood_fence_gate.close");
    public static final SoundEvent NETHER_WOOD_FENCE_GATE_OPEN =
            sound("block.nether_wood_fence_gate.open");
    public static final SoundEvent NETHER_WOOD_PRESSURE_PLATE_CLICK_OFF =
            sound("block.nether_wood_pressure_plate.click_off");
    public static final SoundEvent NETHER_WOOD_PRESSURE_PLATE_CLICK_ON =
            sound("block.nether_wood_pressure_plate.click_on");
    public static final SoundEvent NETHER_WOOD_TRAPDOOR_CLOSE =
            sound("block.nether_wood_trapdoor.close");
    public static final SoundEvent NETHER_WOOD_TRAPDOOR_OPEN =
            sound("block.nether_wood_trapdoor.open");
    public static final SoundEvent CRIMSON_FOREST_ADDITIONS =
            sound("ambient.crimson_forest.additions");
    public static final SoundEvent CRIMSON_FOREST_LOOP =
            sound("ambient.crimson_forest.loop");
    public static final SoundEvent CRIMSON_FOREST_MOOD =
            sound("ambient.crimson_forest.mood");
    public static final SoundEvent WARPED_FOREST_ADDITIONS =
            sound("ambient.warped_forest.additions");
    public static final SoundEvent WARPED_FOREST_LOOP =
            sound("ambient.warped_forest.loop");
    public static final SoundEvent WARPED_FOREST_MOOD =
            sound("ambient.warped_forest.mood");
    public static final SoundEvent NETHER_WASTES_LOOP = sound("ambient.nether_wastes.loop");
    public static final SoundEvent NETHER_WASTES_ADDITIONS = sound("ambient.nether_wastes.additions");
    public static final SoundEvent NETHER_WASTES_MOOD = sound("ambient.nether_wastes.mood");
    public static final SoundEvent SOUL_SAND_VALLEY_LOOP = sound("ambient.soul_sand_valley.loop");
    public static final SoundEvent SOUL_SAND_VALLEY_ADDITIONS = sound("ambient.soul_sand_valley.additions");
    public static final SoundEvent SOUL_SAND_VALLEY_MOOD = sound("ambient.soul_sand_valley.mood");
    public static final SoundEvent BASALT_DELTAS_LOOP = sound("ambient.basalt_deltas.loop");
    public static final SoundEvent BASALT_DELTAS_ADDITIONS = sound("ambient.basalt_deltas.additions");
    public static final SoundEvent BASALT_DELTAS_MOOD = sound("ambient.basalt_deltas.mood");
    public static final SoundEvent NETHER_WASTES_MUSIC = sound("music.nether.nether_wastes");
    public static final SoundEvent SOUL_SAND_VALLEY_MUSIC = sound("music.nether.soul_sand_valley");
    public static final SoundEvent CRIMSON_FOREST_MUSIC = sound("music.nether.crimson_forest");
    public static final SoundEvent WARPED_FOREST_MUSIC = sound("music.nether.warped_forest");
    public static final SoundEvent BASALT_DELTAS_MUSIC = sound("music.nether.basalt_deltas");
    public static final SoundEvent AXE_STRIP = sound("item.axe.strip");
    public static final SoundEvent AXE_SCRAPE = sound("item.axe.scrape");
    public static final SoundEvent AXE_WAX_OFF = sound("item.axe.wax_off");
    public static final SoundEvent HONEYCOMB_WAX_ON = sound("item.honeycomb.wax_on");
    public static final SoundEvent SPYGLASS_USE = sound("item.spyglass.use");
    public static final SoundEvent SPYGLASS_STOP_USING = sound("item.spyglass.stop_using");
    public static final SoundEvent CAKE_ADD_CANDLE = sound("block.cake.add_candle");
    public static final SoundEvent CANDLE_AMBIENT = sound("block.candle.ambient");
    public static final SoundEvent CANDLE_EXTINGUISH = sound("block.candle.extinguish");
    public static final SoundType DRIPSTONE_BLOCK = blockSoundType("dripstone_block");
    public static final SoundType POINTED_DRIPSTONE = blockSoundType("pointed_dripstone");
    public static final SoundType POWDER_SNOW = blockSoundType("powder_snow");
    public static final SoundType CHAIN = blockSoundType("chain");
    public static final SoundType LANTERN = blockSoundType("lantern");
    public static final SoundType SOUL_SOIL = blockSoundType("soul_soil");
    public static final SoundType NETHER_GOLD_ORE = blockSoundType("nether_gold_ore");
    public static final SoundEvent SOUL_ESCAPE = sound("particle.soul_escape");
    public static final SoundType BAMBOO = blockSoundType("bamboo");
    public static final SoundType SCAFFOLDING = blockSoundType("scaffolding");
    public static final SoundType BAMBOO_SAPLING = new SoundType(1.0F, 1.0F,
            sound("block.bamboo_sapling.break"), BAMBOO.getStepSound(),
            sound("block.bamboo_sapling.place"), sound("block.bamboo_sapling.hit"), BAMBOO.getFallSound());
    public static final SoundType CANDLE = blockSoundType("candle");
    public static final SoundType SPAWNER = blockSoundType("spawner");
    public static final SoundEvent AIR_BUBBLE_POP = sound("ui.air_bubble.pop");
    public static final SoundEvent POINTED_DRIPSTONE_DRIP_WATER =
            sound("block.pointed_dripstone.drip_water");
    public static final SoundEvent POINTED_DRIPSTONE_DRIP_LAVA =
            sound("block.pointed_dripstone.drip_lava");
    public static final SoundEvent POINTED_DRIPSTONE_DRIP_WATER_CAULDRON =
            sound("block.pointed_dripstone.drip_water_into_cauldron");
    public static final SoundEvent POINTED_DRIPSTONE_DRIP_LAVA_CAULDRON =
            sound("block.pointed_dripstone.drip_lava_into_cauldron");
    public static final SoundEvent POINTED_DRIPSTONE_LAND =
            sound("block.pointed_dripstone.land");
    public static final SoundEvent BUCKET_FILL_POWDER_SNOW =
            sound("item.bucket.fill_powder_snow");
    public static final SoundEvent BUCKET_EMPTY_POWDER_SNOW =
            sound("item.bucket.empty_powder_snow");
    public static final SoundEvent SKELETON_CONVERTED_TO_STRAY =
            sound("entity.skeleton.converted_to_stray");
    public static final SoundEvent PLAYER_HURT_FREEZE =
            sound("entity.player.hurt_freeze");
    public static final SoundEvent BEACON_ACTIVATE = sound("block.beacon.activate");
    public static final SoundEvent BEACON_AMBIENT = sound("block.beacon.ambient");
    public static final SoundEvent BEACON_DEACTIVATE = sound("block.beacon.deactivate");
    public static final SoundEvent BEACON_POWER_SELECT = sound("block.beacon.power_select");
    public static final SoundEvent CONDUIT_ACTIVATE = sound("block.conduit.activate");
    public static final SoundEvent CONDUIT_AMBIENT = sound("block.conduit.ambient");
    public static final SoundEvent CONDUIT_AMBIENT_SHORT = sound("block.conduit.ambient_short");
    public static final SoundEvent CONDUIT_ATTACK_TARGET = sound("block.conduit.attack_target");
    public static final SoundEvent CONDUIT_DEACTIVATE = sound("block.conduit.deactivate");
    public static final SoundEvent BUBBLE_COLUMN_UPWARDS_AMBIENT =
            sound("block.bubble_column.upwards_ambient");
    public static final SoundEvent BUBBLE_COLUMN_WHIRLPOOL_AMBIENT =
            sound("block.bubble_column.whirlpool_ambient");
    public static final SoundEvent BUBBLE_COLUMN_UPWARDS_INSIDE =
            sound("block.bubble_column.upwards_inside");
    public static final SoundEvent BUBBLE_COLUMN_WHIRLPOOL_INSIDE =
            sound("block.bubble_column.whirlpool_inside");
    public static final SoundEvent VINE_STEP = sound("block.vine.step");
    public static final SoundEvent PUMPKIN_CARVE = sound("block.pumpkin.carve");
    public static final SoundEvent PIGLIN_ADMIRING_ITEM = sound("entity.piglin.admiring_item");
    public static final SoundEvent PIGLIN_AMBIENT = sound("entity.piglin.ambient");
    public static final SoundEvent PIGLIN_ANGRY = sound("entity.piglin.angry");
    public static final SoundEvent PIGLIN_CELEBRATE = sound("entity.piglin.celebrate");
    public static final SoundEvent PIGLIN_CONVERTED_TO_ZOMBIFIED = sound("entity.piglin.converted_to_zombified");
    public static final SoundEvent PIGLIN_DEATH = sound("entity.piglin.death");
    public static final SoundEvent PIGLIN_HURT = sound("entity.piglin.hurt");
    public static final SoundEvent PIGLIN_JEALOUS = sound("entity.piglin.jealous");
    public static final SoundEvent PIGLIN_RETREAT = sound("entity.piglin.retreat");
    public static final SoundEvent PIGLIN_STEP = sound("entity.piglin.step");
    public static final SoundEvent PIGLIN_BRUTE_AMBIENT = sound("entity.piglin_brute.ambient");
    public static final SoundEvent PIGLIN_BRUTE_ANGRY = sound("entity.piglin_brute.angry");
    public static final SoundEvent PIGLIN_BRUTE_CONVERTED_TO_ZOMBIFIED = sound("entity.piglin_brute.converted_to_zombified");
    public static final SoundEvent PIGLIN_BRUTE_DEATH = sound("entity.piglin_brute.death");
    public static final SoundEvent PIGLIN_BRUTE_HURT = sound("entity.piglin_brute.hurt");
    public static final SoundEvent PIGLIN_BRUTE_STEP = sound("entity.piglin_brute.step");
    public static final SoundEvent ZOMBIFIED_PIGLIN_AMBIENT = sound("entity.zombified_piglin.ambient");
    public static final SoundEvent ZOMBIFIED_PIGLIN_ANGRY = sound("entity.zombified_piglin.angry");
    public static final SoundEvent ZOMBIFIED_PIGLIN_DEATH = sound("entity.zombified_piglin.death");
    public static final SoundEvent ZOMBIFIED_PIGLIN_HURT = sound("entity.zombified_piglin.hurt");
    public static final SoundEvent STRIDER_AMBIENT = sound("entity.strider.ambient");
    public static final SoundEvent STRIDER_DEATH = sound("entity.strider.death");
    public static final SoundEvent STRIDER_EAT = sound("entity.strider.eat");
    public static final SoundEvent STRIDER_HAPPY = sound("entity.strider.happy");
    public static final SoundEvent STRIDER_HURT = sound("entity.strider.hurt");
    public static final SoundEvent STRIDER_RETREAT = sound("entity.strider.retreat");
    public static final SoundEvent STRIDER_SADDLE = sound("entity.strider.saddle");
    public static final SoundEvent STRIDER_STEP = sound("entity.strider.step");
    public static final SoundEvent STRIDER_STEP_LAVA = sound("entity.strider.step_lava");
    public static final SoundEvent HOGLIN_AMBIENT = sound("entity.hoglin.ambient");
    public static final SoundEvent HOGLIN_ANGRY = sound("entity.hoglin.angry");
    public static final SoundEvent HOGLIN_ATTACK = sound("entity.hoglin.attack");
    public static final SoundEvent HOGLIN_CONVERTED_TO_ZOMBIFIED = sound("entity.hoglin.converted_to_zombified");
    public static final SoundEvent HOGLIN_DEATH = sound("entity.hoglin.death");
    public static final SoundEvent HOGLIN_HURT = sound("entity.hoglin.hurt");
    public static final SoundEvent HOGLIN_RETREAT = sound("entity.hoglin.retreat");
    public static final SoundEvent HOGLIN_STEP = sound("entity.hoglin.step");
    public static final SoundEvent ZOGLIN_AMBIENT = sound("entity.zoglin.ambient");
    public static final SoundEvent ZOGLIN_ANGRY = sound("entity.zoglin.angry");
    public static final SoundEvent ZOGLIN_ATTACK = sound("entity.zoglin.attack");
    public static final SoundEvent ZOGLIN_DEATH = sound("entity.zoglin.death");
    public static final SoundEvent ZOGLIN_HURT = sound("entity.zoglin.hurt");
    public static final SoundEvent ZOGLIN_STEP = sound("entity.zoglin.step");

    private FFDSounds() {
    }

    public static SoundEvent[] all() {
        return ALL.toArray(new SoundEvent[0]);
    }

    private static java.util.Map<String, SoundEvent> royalCatSounds() {
        java.util.Map<String, SoundEvent> sounds = new java.util.HashMap<>();
        for (String action : new String[]{"ambient", "stray_ambient", "beg_for_food", "eat",
                "hiss", "hurt", "death", "purr", "purreow"}) {
            sounds.put("entity.cat." + action, sound("entity.cat_royal." + action));
        }
        return sounds;
    }

    public static SoundEvent royalCatSound(SoundEvent original) {
        return ROYAL_CAT_SOUNDS.getOrDefault(original.getRegistryName().getResourcePath(), original);
    }

    private static SoundType blockSoundType(String name) {
        String prefix = "block." + name + ".";
        return new SoundType(1.0F, 1.0F, sound(prefix + "break"), sound(prefix + "step"),
                sound(prefix + "place"), sound(prefix + "hit"), sound(prefix + "fall"));
    }

    private static SoundEvent sound(String name) {
        ResourceLocation id = new ResourceLocation(FarmerFutureDelight.MODID, name);
        SoundEvent event = new SoundEvent(id).setRegistryName(id);
        ALL.add(event);
        return event;
    }
}
