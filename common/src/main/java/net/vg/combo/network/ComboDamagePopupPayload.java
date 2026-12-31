package net.vg.combo.network;

//? if >=1.21 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.vg.combo.util.ComboIds;

public record ComboDamagePopupPayload(int entityId, float damage, int kind, boolean killed) implements CustomPacketPayload {
    public static final int NORMAL = 0, FINISHER = 1, BLEED = 2, FIRE = 3, BACKSTAB = 4, SPLASH = 5;

    public static final CustomPacketPayload.Type<ComboDamagePopupPayload> TYPE =
            new CustomPacketPayload.Type<>(ComboIds.id("damage_popup"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ComboDamagePopupPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ComboDamagePopupPayload::entityId,
            ByteBufCodecs.FLOAT, ComboDamagePopupPayload::damage,
            ByteBufCodecs.VAR_INT, ComboDamagePopupPayload::kind,
            ByteBufCodecs.BOOL, ComboDamagePopupPayload::killed,
            ComboDamagePopupPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
//? } else {
/*import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.vg.combo.util.ComboIds;

public record ComboDamagePopupPayload(int entityId, float damage, int kind, boolean killed) implements ComboLegacyPayload {
    public static final int NORMAL = 0, FINISHER = 1, BLEED = 2, FIRE = 3, BACKSTAB = 4, SPLASH = 5;

    public static final Identifier ID = ComboIds.id("damage_popup");

    public ComboDamagePopupPayload(FriendlyByteBuf buffer) {
        this(buffer.readVarInt(), buffer.readFloat(), buffer.readVarInt(), buffer.readBoolean());
    }

    @Override public Identifier id() { return ID; }
    @Override public void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(entityId);
        buffer.writeFloat(damage);
        buffer.writeVarInt(kind);
        buffer.writeBoolean(killed);
    }
}
*///? }
