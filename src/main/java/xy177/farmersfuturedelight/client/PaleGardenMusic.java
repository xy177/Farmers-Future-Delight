package xy177.farmersfuturedelight.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.sound.SoundEvent.SoundSourceEvent;
import net.minecraftforge.client.event.sound.SoundLoadEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import paulscode.sound.SoundSystem;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class PaleGardenMusic {
    private static final List<MusicChannel> CHANNELS = new ArrayList<>();
    private static float gain = 1.0F;

    private PaleGardenMusic() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void suppressNewMusic(PlaySoundEvent event) {
        ISound sound = event.getResultSound();
        if (sound != null && sound.getCategory() == SoundCategory.MUSIC && isPaleGarden()) {
            event.setResultSound(null);
        }
    }

    @SubscribeEvent
    public static void onSource(SoundSourceEvent event) {
        if (event.getSound().getCategory() == SoundCategory.MUSIC) {
            CHANNELS.add(new MusicChannel(event));
        }
    }

    @SubscribeEvent
    public static void onSoundLoad(SoundLoadEvent event) {
        CHANNELS.clear();
        gain = 1.0F;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        float target = isPaleGarden() ? 0.0F : 1.0F;
        float previous = gain;
        if (target > gain) {
            gain = Math.min(target, gain + MathHelper.clamp(gain, 0.0005F, 0.005F));
        } else if (target < gain) {
            gain = 0.97F * gain + 0.03F * target;
            if (gain - target < 0.0001F) {
                gain = target;
            }
        }
        Iterator<MusicChannel> channels = CHANNELS.iterator();
        while (channels.hasNext()) {
            MusicChannel channel = channels.next();
            if (!channel.manager.isSoundPlaying(channel.sound)) {
                channels.remove();
            } else if (gain == 0.0F) {
                channel.manager.stopSound(channel.sound);
                channels.remove();
            } else if (gain != 1.0F || previous != 1.0F) {
                channel.setGain(gain);
            }
        }
    }

    public static boolean isPaleGarden() {
        Minecraft client = Minecraft.getMinecraft();
        return client.world != null && client.player != null
                && client.world.getBiome(client.player.getPosition()) == FFDBiomes.PALE_GARDEN
                && !OverworldBiomeMusic.hasCaveMusic(client);
    }

    private static final class MusicChannel {
        private final ISound sound;
        private final SoundManager manager;
        private final String id;
        private final SoundSystem system;

        MusicChannel(SoundSourceEvent event) {
            sound = event.getSound();
            manager = event.getManager();
            id = event.getUuid();
            system = ObfuscationReflectionHelper.getPrivateValue(SoundManager.class, manager, "field_148620_e");
        }

        void setGain(float gain) {
            if (system != null) {
                float category = Minecraft.getMinecraft().gameSettings.getSoundLevel(SoundCategory.MUSIC);
                system.setVolume(id, MathHelper.clamp(sound.getVolume() * category, 0.0F, 1.0F) * gain);
            }
        }
    }
}
