package com.wiliel.antiquarium.museum;

import com.wiliel.antiquarium.Antiquarium;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Снимок музея игрока для экрана каталога (сервер → клиент). */
public record MuseumSyncPayload(List<String> found, List<String> where, List<String> displayed,
		int displayedValue, int visitorFame, int claimedLevel) implements CustomPacketPayload {
	public static final Type<MuseumSyncPayload> TYPE = new Type<>(Antiquarium.id("museum_sync"));
	public static final StreamCodec<FriendlyByteBuf, MuseumSyncPayload> STREAM_CODEC =
		StreamCodec.ofMember(MuseumSyncPayload::write, MuseumSyncPayload::read);

	public MuseumSyncPayload {
		found = List.copyOf(found);
		where = List.copyOf(where);
		displayed = List.copyOf(displayed);
	}

	public int totalFame() {
		return displayedValue + visitorFame;
	}

	private void write(FriendlyByteBuf buf) {
		writeList(buf, found);
		writeList(buf, where);
		writeList(buf, displayed);
		buf.writeVarInt(displayedValue);
		buf.writeVarInt(visitorFame);
		buf.writeVarInt(claimedLevel);
	}

	private static MuseumSyncPayload read(FriendlyByteBuf buf) {
		List<String> found = readList(buf);
		List<String> where = readList(buf);
		List<String> displayed = readList(buf);
		return new MuseumSyncPayload(found, where, displayed, buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
	}

	private static void writeList(FriendlyByteBuf buf, List<String> list) {
		buf.writeVarInt(list.size());
		for (String value : list) {
			buf.writeUtf(value == null ? "" : value, 256);
		}
	}

	private static List<String> readList(FriendlyByteBuf buf) {
		int size = Math.min(64, buf.readVarInt());
		List<String> list = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			list.add(buf.readUtf(256));
		}
		return list;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
