package dev.pointless.perftweaks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Every tunable number from the design doc. Lives in config/perftweaks.json on the server.
 * Edit the file and run /pointless reload to apply changes without restarting.
 */
public final class Config {
	// Mod 1: Breathe
	public double breathRestSeconds = 8;
	public double breathBusySeconds = 5;
	public double breathSprintSeconds = 4;
	public double breathPanicSeconds = 3;
	public double passOutSeconds = 5;
	public int hyperventilationBreaths = 4;
	public double hyperventilationWindowSeconds = 3;
	/** Chance that a breath is a huge one: you blow up like a balloon and spin round on the spot letting it out. */
	public double megaBreathChance = 0.05;
	public boolean evilEKey = true;
	public double breathingHeardWithinBlocks = 10;
	public boolean syncBreathingToSkipNight = true;

	// Mod 2: Shoelaces
	public double laceUntieWalkingSeconds = 120;
	public double laceUntieSprintingSeconds = 40;
	public double tripMinSeconds = 4;
	public double tripMaxSeconds = 12;
	public double tieSeconds = 3;

	// Mod 3: Tiny crafting
	public double tinyScale = 0.0625;
	public double tableFallHearts = 3;
	public double giveUpSeconds = 2;
	/** The 2x2 grid in your inventory shrinks you too. Off: inventory crafting works normally. */
	public boolean tinyCraftingInInventory = false;

	// Shoes
	/** The shoe menu opens when this stage starts, and for anyone joining at or after it. 0 = as soon as someone joins. */
	public int shoePickerStage = 1;
	/** Zombies, skeletons, piglins and illagers spawn wearing random shoes you can see. */
	public boolean mobsWearShoes = true;
	public double mobShoeWearChance = 0.85;
	/** Some of them have their laces undone too. */
	public double mobUntiedChance = 0.3;
	/** Chance a mob drops the pair it was wearing when a player kills it. */
	public double wornShoeDropChance = 1.0;
	/** Chance any other mob drops a random pair. */
	public double mobShoeDropChance = 0.03;

	// The run clock (/pointless start): breathing starts straight away, then these switch on by themselves.
	/** Minutes of play after /pointless start before shoelaces switch on. */
	public double lacesAfterMinutes = 10;
	/** Minutes of play after /pointless start before tiny crafting switches on. */
	public double tinyCraftingAfterMinutes = 20;
	/** A boss bar counting down to the next mod. */
	public boolean countdownBar = true;
	/** The countdown says what is coming next. Off: it just says something is coming. */
	public boolean countdownNamesNextMod = false;
	/**
	 * Start the run by itself the first time someone joins a new world in survival, no commands needed
	 * (singleplayer without cheats, or handing the mod to a friend to host). Off: the host types /pointless start.
	 */
	public boolean autoStart = false;

	// General
	public boolean stageTitleCards = true;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config instance = new Config();

	public static Config get() {
		return instance;
	}

	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("perftweaks.json");
		try {
			if (Files.exists(path)) {
				Config loaded = GSON.fromJson(Files.readString(path), Config.class);
				if (loaded != null) {
					instance = loaded;
				}
			}
			// Write back so new settings show up in the file with their defaults.
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(instance));
		} catch (Exception e) {
			PerfTweaks.LOGGER.warn("Could not read {}, using defaults", path, e);
		}
	}

	public static int ticks(double seconds) {
		return Math.max(1, (int) Math.round(seconds * 20));
	}
}
