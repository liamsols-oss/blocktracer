package com.example.blocktracer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Searchable list of every block in the game. */
public class BlockSelectScreen extends Screen {
	private static final int COLUMNS = 2;
	private static final int CELL_WIDTH = 150;
	private static final int ROW = 22;

	private final List<Button> cells = new ArrayList<>();
	private final List<Block> matches = new ArrayList<>();
	private EditBox search;
	private Button previous;
	private Button next;
	private String query = "";
	private int page;

	public BlockSelectScreen() {
		super(Component.literal("Block Tracer"));
	}

	@Override
	protected void init() {
		this.cells.clear();
		int left = this.width / 2 - CELL_WIDTH - 2;
		int fullWidth = CELL_WIDTH * 2 + 4;

		this.search = new EditBox(this.font, left, 36, fullWidth, 20, Component.literal("Search blocks"));
		this.search.setValue(this.query);
		this.search.setResponder(text -> {
			this.query = text;
			this.page = 0;
			this.refresh();
		});
		this.addRenderableWidget(this.search);

		// Fit as many rows as the window has room for.
		int rows = Math.max(1, (this.height - 62 - 74) / ROW);

		for (int i = 0; i < rows * COLUMNS; i++) {
			int slot = i;
			int x = left + i % COLUMNS * (CELL_WIDTH + 4);
			int y = 62 + i / COLUMNS * ROW;
			Button cell = Button.builder(Component.empty(), button -> this.choose(slot))
					.bounds(x, y, CELL_WIDTH, 20).build();
			this.cells.add(cell);
			this.addRenderableWidget(cell);
		}

		int navY = this.height - 70;
		this.previous = Button.builder(Component.literal("< Previous"), button -> {
			this.page--;
			this.refresh();
		}).bounds(left, navY, 90, 20).build();
		this.next = Button.builder(Component.literal("Next >"), button -> {
			this.page++;
			this.refresh();
		}).bounds(left + fullWidth - 90, navY, 90, 20).build();
		this.addRenderableWidget(this.previous);
		this.addRenderableWidget(this.next);

		int y = this.height - 46;
		this.addRenderableWidget(Button.builder(rangeText(), button -> {
			TracerConfig.radius = TracerConfig.next(TracerConfig.RADII, TracerConfig.radius);
			TracerConfig.save();
			button.setMessage(rangeText());
		}).bounds(left, y, 100, 20).build());
		this.addRenderableWidget(Button.builder(linesText(), button -> {
			TracerConfig.maxLines = TracerConfig.next(TracerConfig.LINE_COUNTS, TracerConfig.maxLines);
			TracerConfig.save();
			button.setMessage(linesText());
		}).bounds(left + 102, y, 100, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal("Turn off"), button -> {
			TracerConfig.target = null;
			TracerConfig.save();
			this.onClose();
		}).bounds(left + 204, y, 100, 20).build());

		this.refresh();
		this.setInitialFocus(this.search);
	}

	private static Component rangeText() {
		return Component.literal("Range: " + TracerConfig.radius);
	}

	private static Component linesText() {
		return Component.literal("Max lines: " + TracerConfig.maxLines);
	}

	private static Component nameOf(Block block) {
		return Component.translatable(block.getDescriptionId());
	}

	private int pageCount() {
		return Math.max(1, (this.matches.size() + this.cells.size() - 1) / this.cells.size());
	}

	private void refresh() {
		String wanted = this.query.trim().toLowerCase(Locale.ROOT);
		String wantedId = wanted.replace(' ', '_');
		this.matches.clear();

		for (Block block : BuiltInRegistries.BLOCK) {
			if (block == Blocks.AIR) {
				continue;
			}

			if (TracerConfig.idOf(block).contains(wantedId)
					|| nameOf(block).getString().toLowerCase(Locale.ROOT).contains(wanted)) {
				this.matches.add(block);
			}
		}

		this.page = Math.max(0, Math.min(this.page, this.pageCount() - 1));

		for (int i = 0; i < this.cells.size(); i++) {
			int match = this.page * this.cells.size() + i;
			Button cell = this.cells.get(i);
			// Unused slots become blank, greyed-out buttons.
			boolean used = match < this.matches.size();
			cell.active = used;
			cell.setMessage(used ? nameOf(this.matches.get(match)) : Component.empty());
		}

		this.previous.active = this.page > 0;
		this.next.active = this.page < this.pageCount() - 1;
	}

	private void choose(int slot) {
		int match = this.page * this.cells.size() + slot;

		if (match < this.matches.size()) {
			TracerConfig.target = this.matches.get(match);
			TracerConfig.save();
			this.onClose();
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int middle = this.width / 2;
		String current = TracerConfig.target == null ? "Off" : nameOf(TracerConfig.target).getString();
		graphics.centeredText(this.font, "Block Tracer", middle, 8, 0xFFFFFFFF);
		graphics.centeredText(this.font, "Tracing: " + current, middle, 21, 0xFF55FFFF);
		graphics.centeredText(this.font, "Page " + (this.page + 1) + " / " + this.pageCount(), middle, this.height - 64, 0xFFFFFFFF);
	}

	// Keeps singleplayer running while the menu is open.
	public boolean isPauseScreen() {
		return false;
	}
}
