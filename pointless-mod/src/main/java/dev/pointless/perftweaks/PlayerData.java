package dev.pointless.perftweaks;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;

/** Per-player state for all three mods. Server side only. */
public final class PlayerData {
	// Saved with the world
	public String name = "?";
	public ShoeType shoe = ShoeType.CLEAN_KICKS;
	public boolean pickedShoe;
	public final EnumSet<ShoeType> unlocked = EnumSet.noneOf(ShoeType.class);
	public final Map<String, Integer> stats = new LinkedHashMap<>();
	/** Voice lines this player has already heard (each one only plays the first time). */
	public final EnumSet<VoiceLines.Line> heardLines = EnumSet.noneOf(VoiceLines.Line.class);

	// Breathe
	public float lung = 1f;
	public int suffocationTicks;
	public final ArrayDeque<Long> recentBreaths = new ArrayDeque<>();
	public long hyperUntil = -1;
	public long faintUntil = -1;
	public boolean fainted;
	public boolean inhaledWater;
	public long lastBreathTick = -1000;
	public boolean panicking;
	public boolean slowedBySuffocation;
	/** Breathing waits until this tick while the "don't forget to breathe" line plays. */
	public long breathGraceUntil = -1;

	// Shoelaces
	public boolean untied;
	public int tripCountdown;
	public long lastTripTick = -1000;
	public boolean tieKeyHeld;
	public int tieTicks;
	public long stepCooldownUntil;
	public long nextTieHint;
	public boolean shownTieHelp;

	// Tiny crafting
	public TinyCrafting.Grid grid;
	public int crouchTicks;
	public long lastMiniBreak = -1000;
	public int lastJumpStat;
	public long jumpedAt = -1000;
	public boolean shownTinyHelp;

	// Movement tracking (the server only sees positions, so speed is worked out per tick)
	public Vec3 lastPos;
	public double moved;
	public double movedY;

	// Shoe picker
	public boolean pickerOpen;

	/** The pause menu, chat or settings is open (not an inventory): breathing waits. */
	public boolean menuOpen;

	public void addStat(String stat, int amount) {
		stats.merge(stat, amount, Integer::sum);
	}

	public int stat(String stat) {
		return stats.getOrDefault(stat, 0);
	}

	public boolean owns(ShoeType type) {
		return type.starter() || unlocked.contains(type);
	}

	public void resetBody() {
		lung = 1f;
		suffocationTicks = 0;
		recentBreaths.clear();
		hyperUntil = -1;
		faintUntil = -1;
		fainted = false;
		inhaledWater = false;
		panicking = false;
		slowedBySuffocation = false;
		breathGraceUntil = -1;
		untied = false;
		tieTicks = 0;
		crouchTicks = 0;
		lastPos = null;
	}
}
