package dev.pointless.perftweaks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/** Saves the stage, the run clock, everyone's shoes and the stats into the world folder (perftweaks.json). */
public final class Persist {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static boolean dirty;
	private static long lastSave;

	private Persist() {
	}

	private static Path file(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve("perftweaks.json");
	}

	public static void markDirty() {
		dirty = true;
	}

	public static void load(MinecraftServer server) {
		Path path = file(server);
		if (!Files.exists(path)) {
			return;
		}
		try {
			JsonObject root = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
			ModState.stage = root.has("stage") ? root.get("stage").getAsInt() : 0;
			ModState.paused = root.has("paused") && root.get("paused").getAsBoolean();
			StageClock.running = root.has("clockRunning") && root.get("clockRunning").getAsBoolean();
			StageClock.ticks = root.has("clockTicks") ? root.get("clockTicks").getAsLong() : 0;
			StageClock.everStarted = root.has("clockStarted") ? root.get("clockStarted").getAsBoolean()
					: StageClock.running || StageClock.ticks > 0 || ModState.stage != 0;
			JsonObject players = root.has("players") ? root.getAsJsonObject("players") : new JsonObject();
			for (Map.Entry<String, JsonElement> e : players.entrySet()) {
				UUID uuid;
				try {
					uuid = UUID.fromString(e.getKey());
				} catch (IllegalArgumentException ex) {
					continue;
				}
				JsonObject o = e.getValue().getAsJsonObject();
				PlayerData d = ModState.data(uuid);
				if (o.has("name")) d.name = o.get("name").getAsString();
				if (o.has("shoe")) {
					ShoeType t = ShoeType.byId(o.get("shoe").getAsString());
					if (t != null) d.shoe = t;
				}
				d.pickedShoe = o.has("picked") && o.get("picked").getAsBoolean();
				if (o.has("unlocked")) {
					for (JsonElement u : o.getAsJsonArray("unlocked")) {
						ShoeType t = ShoeType.byId(u.getAsString());
						if (t != null) d.unlocked.add(t);
					}
				}
				if (o.has("stats")) {
					for (Map.Entry<String, JsonElement> s : o.getAsJsonObject("stats").entrySet()) {
						d.stats.put(s.getKey(), s.getValue().getAsInt());
					}
				}
				d.shownTieHelp = o.has("tieHelp") && o.get("tieHelp").getAsBoolean();
				d.shownTinyHelp = o.has("tinyHelp") && o.get("tinyHelp").getAsBoolean();
				if (o.has("heard")) {
					for (JsonElement h : o.getAsJsonArray("heard")) {
						VoiceLines.Line line = VoiceLines.Line.byId(h.getAsString());
						if (line != null) d.heardLines.add(line);
					}
				}
			}
		} catch (Exception ex) {
			PerfTweaks.LOGGER.warn("Could not read {}", path, ex);
		}
	}

	public static void save(MinecraftServer server) {
		JsonObject root = new JsonObject();
		root.addProperty("stage", ModState.stage);
		root.addProperty("paused", ModState.paused);
		root.addProperty("clockRunning", StageClock.running);
		root.addProperty("clockTicks", StageClock.ticks);
		root.addProperty("clockStarted", StageClock.everStarted);
		JsonObject players = new JsonObject();
		for (Map.Entry<UUID, PlayerData> e : ModState.allEntries()) {
			PlayerData d = e.getValue();
			JsonObject o = new JsonObject();
			o.addProperty("name", d.name);
			o.addProperty("shoe", d.shoe.id);
			o.addProperty("picked", d.pickedShoe);
			JsonArray unlocked = new JsonArray();
			d.unlocked.forEach(t -> unlocked.add(t.id));
			o.add("unlocked", unlocked);
			JsonObject stats = new JsonObject();
			d.stats.forEach(stats::addProperty);
			o.add("stats", stats);
			o.addProperty("tieHelp", d.shownTieHelp);
			o.addProperty("tinyHelp", d.shownTinyHelp);
			JsonArray heard = new JsonArray();
			d.heardLines.forEach(l -> heard.add(l.id));
			o.add("heard", heard);
			players.add(e.getKey().toString(), o);
		}
		root.add("players", players);
		Path path = file(server);
		try {
			Files.writeString(path, GSON.toJson(root));
			dirty = false;
		} catch (Exception ex) {
			PerfTweaks.LOGGER.warn("Could not write {}", path, ex);
		}
	}

	/** Saves every minute, or sooner when something important changed. */
	public static void autosave(MinecraftServer server, long now) {
		if ((dirty && now - lastSave > 100) || now - lastSave > 1200) {
			lastSave = now;
			save(server);
		}
	}
}
