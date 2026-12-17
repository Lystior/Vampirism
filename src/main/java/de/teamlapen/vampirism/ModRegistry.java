package de.teamlapen.vampirism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.MapCodec;
import de.teamlapen.vampirism.particle.FlyingBloodParticleOptions;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

import java.util.function.Supplier;

public class ModRegistry {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VampirismMod.MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, VampirismMod.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, VampirismMod.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, VampirismMod.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, VampirismMod.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BLOOD = COMPONENTS.register("blood", () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, BloodBottleItem.CAPACITY)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static final DeferredItem<BloodBottleItem> BLOOD_BOTTLE = ITEMS.registerItem("blood_bottle", BloodBottleItem::new, new Item.Properties().stacksTo(1));

    public static final Supplier<AttachmentType<VampireData>> VAMPIRE = ATTACHMENTS.register("vampire", () -> AttachmentType.serializable(VampireData::new).copyOnDeath().build());
    public static final Supplier<AttachmentType<Integer>> MOB_BLOOD = ATTACHMENTS.register("mob_blood", () -> AttachmentType.builder(() -> -1).serialize(Codec.INT).build());

    public static final DeferredHolder<SoundEvent, SoundEvent> FEEDING_SOUND = SOUNDS.register("entity.vampire_feeding", () -> SoundEvent.createVariableRangeEvent(VampirismMod.id("entity.vampire_feeding")));
    public static final DeferredHolder<ParticleType<?>, ParticleType<FlyingBloodParticleOptions>> FLYING_BLOOD = PARTICLES.register("flying_blood_entity", () -> new ParticleType<FlyingBloodParticleOptions>(false) {
        @Override
        public MapCodec<FlyingBloodParticleOptions> codec() {
            return FlyingBloodParticleOptions.CODEC;
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, FlyingBloodParticleOptions> streamCodec() {
            return FlyingBloodParticleOptions.STREAM_CODEC;
        }
    });
    public static final DeferredHolder<SoundEvent, SoundEvent> BITE_SOUND = SOUNDS.register("entity.vampire_bite", () -> SoundEvent.createVariableRangeEvent(VampirismMod.id("entity.vampire_bite")));

    public record EntityBlood(int blood) {
        public static final Codec<EntityBlood> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.intRange(0, 1000).fieldOf("blood").forGetter(EntityBlood::blood)).apply(i, EntityBlood::new));
    }

    public static final DataMapType<EntityType<?>, EntityBlood> ENTITY_BLOOD = DataMapType.builder(VampirismMod.id("entity_blood"), Registries.ENTITY_TYPE, EntityBlood.CODEC).synced(EntityBlood.CODEC, false).build();

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        COMPONENTS.register(bus);
        ATTACHMENTS.register(bus);
        SOUNDS.register(bus);
        PARTICLES.register(bus);
    }
}
