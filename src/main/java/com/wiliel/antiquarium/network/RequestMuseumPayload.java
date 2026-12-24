package com.wiliel.antiquarium.network;

import com.wiliel.antiquarium.Antiquarium;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Клиент запрашивает у сервера снимок музея для каталога. */
public record RequestMuseumPayload() implements CustomPacketPayload {
	public static final RequestMuseumPayload INSTANCE = new RequestMuseumPayload();
	public static final Type<RequestMuseumPayload> TYPE = new Type<>(Antiquarium.id("request_museum"));
	public static final StreamCodec<io.netty.buffer.ByteBuf, RequestMuseumPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
