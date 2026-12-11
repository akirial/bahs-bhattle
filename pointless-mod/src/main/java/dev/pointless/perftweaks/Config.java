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

	// The run clock (/pointless start, or autoStart). By default everything is on from the start.
	/** Minutes of play after the start before shoelaces switch on. 0 = straight away. */
	public double lacesAfterMinutes = 0;
	/** Minutes of play after the start before tiny crafting switches on. 0 = straight away. */
	public double tinyCraftingAfterMinutes = 0;
	/** While a mod is still to come, a boss bar counts down to it. */
	public boolean countdownBar = true;
	/** The countdown says what is coming next. Off: it just says something is coming. */
	public boolean countdownNamesNextMod = false;
	/**
	 * Start the run by itself the first time someone joins a new world in survival, no commands needed
	 * (singleplayer without cheats, or handing the mod to a friend to host). Off: the host types /pointless start.
	 */
	public boolean autoStart = true;

	// Voice lines
	/**
	 * A goofy voice line (and a title card) the first time each thing happens to each player: running out of air,
	 * forgetting to breathe, a lace coming undone, the first trip, the first shrink. Off: title cards when each mod
	 * switches on instead.
	 */
	public boolean voiceLines = true;
	public double voiceVolume = 1.0;
	/** Breathing waits this long while its intro plays, and so does the first trip. Raise it if you record longer lines. */
	public double introGraceSeconds = 7;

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
