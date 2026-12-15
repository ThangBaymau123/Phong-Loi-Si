package vn.raeke.pls;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.Vec3d;

final class Packets {
    static final int FLIGHT = 0, WIND = 1, THUNDER = 2, EQUIP = 3;

    record Airborne(int player,boolean flying,boolean windup) implements CustomPayload {
        Airborne(int player,boolean flying) { this(player,flying,false); }
        static final Id<Airborne> ID = new Id<>(PhongLoiSi.id("airborne"));
        static final PacketCodec<RegistryByteBuf,Airborne> CODEC = PacketCodec.of(
            (p,b) -> b.writeVarInt(p.player).writeBoolean(p.flying).writeBoolean(p.windup),
            b -> new Airborne(b.readVarInt(),b.readBoolean(),b.readBoolean()));
        public Id<Airborne> getId() { return ID; }
    }

    record Cast(int skill) implements CustomPayload {
        static final Id<Cast> ID = new Id<>(PhongLoiSi.id("cast"));
        static final PacketCodec<RegistryByteBuf, Cast> CODEC = PacketCodec.of(
                (p,b) -> b.writeByte(p.skill), b -> new Cast(b.readByte()));
        public Id<Cast> getId() { return ID; }
    }

    record Flash(int skill, Vec3d from, Vec3d to) implements CustomPayload {
        static final Id<Flash> ID = new Id<>(PhongLoiSi.id("flash"));
        static final PacketCodec<RegistryByteBuf, Flash> CODEC = PacketCodec.of(
                (p,b) -> { b.writeByte(p.skill); b.writeVec3d(p.from); b.writeVec3d(p.to); },
                b -> new Flash(b.readByte(), b.readVec3d(), b.readVec3d()));
        public Id<Flash> getId() { return ID; }
    }

    record Energy(int charges, int refill, int wind, int blink) implements CustomPayload {
        static final Id<Energy> ID = new Id<>(PhongLoiSi.id("energy"));
        static final PacketCodec<RegistryByteBuf, Energy> CODEC = PacketCodec.of(
                (p,b) -> b.writeByte(p.charges).writeByte(p.refill).writeByte(p.wind).writeByte(p.blink),
                b -> new Energy(b.readByte(), b.readByte(), b.readByte(), b.readByte()));
        public Id<Energy> getId() { return ID; }
    }
}
