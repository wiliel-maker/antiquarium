package com.wiliel.antiquarium.network;

import com.wiliel.antiquarium.Antiquarium;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Итог мини-игры реставрации: индекс трофея, всего ошибок и успех (клиент → сервер).
 * Успех передаётся явно: у маски шамана жизни сбрасываются на каждом раунде,
 * поэтому суммарных ошибок может быть больше трёх при успешной реставрации.
 */
public record RestorationPayload(int artifactOrdinal, int mistakes, boolean success) implements CustomPacketPayload {
	public static final Type<RestorationPayload> TYPE = new Type<>(Antiquarium.id("restoration_result"));
	public static final StreamCodec<FriendlyByteBuf, RestorationPayload> STREAM_CODEC =
		StreamCodec.ofMember(RestorationPayload::write, RestorationPayload::read);

	private void write(FriendlyByteBuf buf) {
		buf.writeVarInt(artifactOrdinal);
		buf.writeVarInt(mistakes);
		buf.writeBoolean(success);
	}

	private static RestorationPayload read(FriendlyByteBuf buf) {
		return new RestorationPayload(buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
