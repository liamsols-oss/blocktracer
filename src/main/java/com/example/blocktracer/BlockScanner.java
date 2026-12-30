package com.example.blocktracer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;

/**
 * Searches the cube around the player for the chosen block. The work is spread
 * over many ticks so the game doesn't stutter.
 */
public final class BlockScanner {
	private static final int CHECKS_PER_TICK = 60_000;
	private static final int MAX_MATCHES = 20_000;

	/** Finished results, nearest first. */
	private static List<BlockPos> found = List.of();

	private static List<BlockPos> pending = new ArrayList<>();
	private static Object scanLevel;
	private static Block scanBlock;
	private static int scanRadius;
	private static int centerX, centerY, centerZ;
	private static int index;

	private BlockScanner() {
	}

	public static List<BlockPos> found() {
		return found;
	}

	public static void tick(Minecraft client) {
		Block target = TracerConfig.target;

		if (client.level == null || client.player == null || target == null) {
			found = List.of();
			scanLevel = null;
			return;
		}

		if (scanLevel != client.level || scanBlock != target || scanRadius != TracerConfig.radius) {
			// Something changed (world, block or range): drop old results and start over.
			found = List.of();
			scanLevel = client.level;
			scanBlock = target;
			scanRadius = TracerConfig.radius;
			begin(client);
		}

		int size = scanRadius * 2 + 1;
		int total = size * size * size;
		int end = Math.min(total, index + CHECKS_PER_TICK);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		for (; index < end; index++) {
			int x = centerX - scanRadius + index % size;
			int z = centerZ - scanRadius + index / size % size;
			int y = centerY - scanRadius + index / size / size;
			pos.set(x, y, z);

			if (client.level.getBlockState(pos).is(target)) {
				pending.add(new BlockPos(x, y, z));

				if (pending.size() >= MAX_MATCHES) {
					index = total;
					break;
				}
			}
		}

		if (index >= total) {
			double px = client.player.getX();
			double py = client.player.getY();
			double pz = client.player.getZ();
			pending.sort(Comparator.comparingDouble(p -> {
				double dx = p.getX() + 0.5 - px;
				double dy = p.getY() + 0.5 - py;
				double dz = p.getZ() + 0.5 - pz;
				return dx * dx + dy * dy + dz * dz;
			}));
			found = List.copyOf(pending);
			begin(client);
		}
	}

	private static void begin(Minecraft client) {
		pending = new ArrayList<>();
		index = 0;
		centerX = (int) Math.floor(client.player.getX());
		centerY = (int) Math.floor(client.player.getY());
		centerZ = (int) Math.floor(client.player.getZ());
	}
}
