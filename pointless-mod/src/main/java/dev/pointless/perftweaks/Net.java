package dev.pointless.perftweaks;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Network messages between the game and the server. */
public final class Net {
	private Net() {
	}

	/** Player pressed E. */
	public record Breathe() implements CustomPacketPayload {
		public static final Type<Breathe> TYPE = new Type<>(PerfTweaks.id("breathe"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Breathe> CODEC = StreamCodec.unit(new Breathe());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** A menu that pauses breathing (pause menu, chat, settings; not an inventory) opened or closed. */
	public record MenuOpen(boolean open) implements CustomPacketPayload {
		public static final Type<MenuOpen> TYPE = new Type<>(PerfTweaks.id("menu_open"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MenuOpen> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, MenuOpen::open, MenuOpen::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Player started or stopped holding G (tie shoelace). */
	public record TieKey(boolean held) implements CustomPacketPayload {
		public static final Type<TieKey> TYPE = new Type<>(PerfTweaks.id("tie_key"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TieKey> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, TieKey::held, TieKey::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Everything the HUD needs, sent every tick while a stage is running. */
	public record State(int stage, boolean paused, float lung, float suffocation, float tie, int flags) implements CustomPacketPayload {
		public static final int SUFFOCATING = 1;
		public static final int UNDERWATER = 2;
		public static final int UNTIED = 4;
		public static final int HYPERVENTILATING = 8;
		public static final int FAINTED = 16;
		public static final int TINY = 32;
		public static final int EVIL_E = 64;
		public static final int EXEMPT = 128;

		public static final Type<State> TYPE = new Type<>(PerfTweaks.id("state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = CustomPacketPayload.codec(State::write, State::read);

		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeByte(stage);
			buf.writeBoolean(paused);
			buf.writeFloat(lung);
			buf.writeFloat(suffocation);
			buf.writeFloat(tie);
			buf.writeVarInt(flags);
		}

		private static State read(RegistryFriendlyByteBuf buf) {
			return new State(buf.readByte(), buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt());
		}

		public boolean has(int flag) {
			return (flags & flag) != 0;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Tells the tripping player's game to dip the camera. 0 = stumble, 1 = drop, 2 = face-plant. */
	public record Trip(byte kind) implements CustomPacketPayload {
		public static final Type<Trip> TYPE = new Type<>(PerfTweaks.id("trip"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Trip> CODEC = StreamCodec.composite(ByteBufCodecs.BYTE, Trip::kind, Trip::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Play one of the voice lines (see VoiceLines) to this player only. */
	public record Voice(String line, float volume) implements CustomPacketPayload {
		public static final Type<Voice> TYPE = new Type<>(PerfTweaks.id("voice"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Voice> CODEC = StreamCodec.composite(
				ByteBufCodecs.stringUtf8(32), Voice::line, ByteBufCodecs.FLOAT, Voice::volume, Voice::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * What other players should SEE about a player: chest breathing, shoelaces, blue face.
	 * Sent to everyone who can see that player (and to the player themselves).
	 */
	public record Visual(int entityId, byte event, int flags, float lung, byte shoe, float size) implements CustomPacketPayload {
		public static final byte EVENT_UPDATE = 0;
		public static final byte EVENT_BREATH = 1;
		public static final byte EVENT_SNAP = 2;

		public static final int UNTIED = 1;
		public static final int TYING = 2;
		public static final int SUFFOCATING = 4;
		public static final int HYPERVENTILATING = 8;
		public static final int FAINTED = 16;

		public static final Type<Visual> TYPE = new Type<>(PerfTweaks.id("visual"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Visual> CODEC = CustomPacketPayload.codec(Visual::write, Visual::read);

		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(entityId);
			buf.writeByte(event);
			buf.writeVarInt(flags);
			buf.writeFloat(lung);
			buf.writeByte(shoe);
			buf.writeFloat(size);
		}

		private static Visual read(RegistryFriendlyByteBuf buf) {
			return new Visual(buf.readVarInt(), buf.readByte(), buf.readVarInt(), buf.readFloat(), buf.readByte(), buf.readFloat());
		}

		public boolean has(int flag) {
			return (flags & flag) != 0;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server asks the game to show the shoe picker. unlocked is a bit mask of ShoeType ordinals. */
	public record OpenShoePicker(int current, int unlocked) implements CustomPacketPayload {
		public static final Type<OpenShoePicker> TYPE = new Type<>(PerfTweaks.id("open_shoe_picker"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenShoePicker> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, OpenShoePicker::current, ByteBufCodecs.VAR_INT, OpenShoePicker::unlocked, OpenShoePicker::new);

		public boolean isUnlocked(ShoeType type) {
			return type.starter() || (unlocked & (1 << type.ordinal())) != 0;
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The player picked a pair in the menu (-1 = closed without picking). */
	public record PickShoe(int shoe) implements CustomPacketPayload {
		public static final Type<PickShoe> TYPE = new Type<>(PerfTweaks.id("pick_shoe"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PickShoe> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, PickShoe::shoe, PickShoe::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Left-click on a tiny crafting square: break whatever was built there. */
	public record MiniBreak(int cell) implements CustomPacketPayload {
		public static final Type<MiniBreak> TYPE = new Type<>(PerfTweaks.id("mini_break"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MiniBreak> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MiniBreak::cell, MiniBreak::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * The tiny crafting grid you are standing on, so your game knows where the mini blocks are and can bump into them.
	 * Size 0 means you are not on one. Each cell is a {@link MiniBlocks#code} value.
	 */
	public record TinyGrid(BlockPos pos, int size, boolean table, double top, int[] cells) implements CustomPacketPayload {
		public static final TinyGrid NONE = new TinyGrid(BlockPos.ZERO, 0, false, 0, new int[0]);
		public static final Type<TinyGrid> TYPE = new Type<>(PerfTweaks.id("tiny_grid"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TinyGrid> CODEC = CustomPacketPayload.codec(TinyGrid::write, TinyGrid::read);

		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeBlockPos(pos);
			buf.writeVarInt(size);
			buf.writeBoolean(table);
			buf.writeDouble(top);
			buf.writeVarInt(cells.length);
			for (int c : cells) {
				buf.writeVarInt(c);
			}
		}

		private static TinyGrid read(RegistryFriendlyByteBuf buf) {
			BlockPos pos = buf.readBlockPos();
			int size = buf.readVarInt();
			boolean table = buf.readBoolean();
			double top = buf.readDouble();
			int n = buf.readVarInt();
			if (n < 0 || n > 64) {
				throw new IllegalArgumentException("Bad grid size " + n);
			}
			int[] cells = new int[n];
			for (int i = 0; i < n; i++) {
				cells[i] = buf.readVarInt();
			}
			return new TinyGrid(pos, size, table, top, cells);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
