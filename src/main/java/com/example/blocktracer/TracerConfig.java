package com.example.blocktracer;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import net.fabricmc.loader.api.FabricLoader;

/** Current settings, remembered in config/blocktracer.properties. */
public final class TracerConfig {
	public static final int[] RADII = {16, 32, 48, 64};
	public static final int[] LINE_COUNTS = {1, 5, 20, 100};

	/** Block to trace, or null when tracing is off. */
	public static Block target;
	public static int radius = 32;
	public static int maxLines = 5;

	private TracerConfig() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("blocktracer.properties");
	}

	public static void load() {
		Properties props = new Properties();

		if (Files.exists(file())) {
			try (Reader reader = Files.newBufferedReader(file())) {
				props.load(reader);
			} catch (IOException | IllegalArgumentException e) {
				return; // unreadable file: keep the defaults
			}
		}

		radius = pick(RADII, props.getProperty("radius"), radius);
		maxLines = pick(LINE_COUNTS, props.getProperty("maxLines"), maxLines);
		String id = props.getProperty("block", "");

		for (Block block : BuiltInRegistries.BLOCK) {
			if (idOf(block).equals(id)) {
				target = block;
				break;
			}
		}
	}

	public static void save() {
		Properties props = new Properties();
		props.setProperty("block", target == null ? "" : idOf(target));
		props.setProperty("radius", Integer.toString(radius));
		props.setProperty("maxLines", Integer.toString(maxLines));

		try (Writer writer = Files.newBufferedWriter(file())) {
			props.store(writer, "Block Tracer");
		} catch (IOException e) {
			// Not fatal: the settings just won't be remembered.
		}
	}

	public static String idOf(Block block) {
		return BuiltInRegistries.BLOCK.getKey(block).toString();
	}

	/** Next value in the list, wrapping around. */
	public static int next(int[] options, int current) {
		for (int i = 0; i < options.length; i++) {
			if (options[i] == current) {
				return options[(i + 1) % options.length];
			}
		}

		return options[0];
	}

	private static int pick(int[] options, String saved, int fallback) {
		for (int option : options) {
			if (Integer.toString(option).equals(saved)) {
				return option;
			}
		}

		return fallback;
	}
}
