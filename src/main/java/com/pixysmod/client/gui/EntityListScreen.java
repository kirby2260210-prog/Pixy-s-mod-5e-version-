package com.pixysmod.client.gui;

import com.pixysmod.client.Config;
import com.pixysmod.client.module.Highlighter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Searchable two-column list of every living entity type. */
public class EntityListScreen extends BaseScreen {
	private static final int CELL_W = 120;
	private static final int ROW = 20;
	private static final int SWITCH_X = 88;
	private static final int SWITCH_W = 50;

	private record Choice(String id, String name) {
	}

	private final Screen parent;
	private final List<Choice> all = new ArrayList<>();
	private List<Choice> shown = new ArrayList<>();
	private String query = "";
	private int scroll;
	private int loaded;

	public EntityListScreen(Screen parent) {
		super("Highlighter");
		this.parent = parent;
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			// Living things only: mobs, villagers, golems, players, armour stands
			if (DefaultAttributes.hasSupplier(type)) {
				all.add(new Choice(Highlighter.id(type), type.getDescription().getString()));
			}
		}
		all.sort(Comparator.comparing(Choice::name));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int panelHeight() {
		return Math.min(height - 16, 250);
	}

	private int top() {
		return (height - panelHeight()) / 2;
	}

	private int visibleRows() {
		return (panelHeight() - 64) / ROW;
	}

	@Override
	protected void init() {
		EditBox search = new EditBox(font, left() + 18, top() + 43, WIDTH - 36, 12, Component.literal("Search"));
		search.setBordered(false);
		search.setHint(ui("Search..."));
		search.setValue(query);
		search.setResponder(text -> {
			query = text;
			scroll = 0;
			filter();
		});
		addRenderableWidget(search);
		setInitialFocus(search);
		filter();
		loaded = Highlighter.loadedCount();
	}

	private void filter() {
		String q = query.toLowerCase(Locale.ROOT).trim();
		shown = all.stream()
				.filter(c -> c.name().toLowerCase(Locale.ROOT).contains(q) || c.id().contains(q))
				.toList();
	}

	@Override
	public void tick() {
		loaded = Highlighter.loadedCount();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		int x = left(), y = top();
		panel(g, x, y, panelHeight(), "Highlighter", "Selected and loaded: " + loaded);
		gearButton(g, x + WIDTH - 30, y + 9, mx, my);
		toggle(g, x + WIDTH - SWITCH_X, y + 10, SWITCH_W, 16, Config.get().highlighter);
		round(g, x + 8, y + 38, WIDTH - 16, 18, 9, CARD);
		ring(g, x + 8, y + 38, WIDTH - 16, 18, 9, 0x24FFFFFF);

		int end = Math.min(shown.size(), (scroll + visibleRows()) * 2);
		for (int i = scroll * 2; i < end; i++) {
			Choice c = shown.get(i);
			int cx = cellX(i), cy = cellY(i);
			boolean on = Config.get().targets.contains(c.id());
			rounded(g, cx, cy, CELL_W, ROW - 2, inside(mx, my, cx, cy, CELL_W, ROW - 2) ? CARD_HOVER : CARD);
			g.text(font, ui(fit(c.name(), CELL_W - 24)), cx + 5, cy + 5, TEXT, true);
			round(g, cx + CELL_W - 16, cy + 3, 12, 12, 4, on ? accent() : OFF);
			if (!on) round(g, cx + CELL_W - 15, cy + 4, 10, 10, 3, 0xE017191F);
		}
		super.extractRenderState(g, mx, my, delta);
	}

	private String fit(String text, int max) {
		while (!text.isEmpty() && font.width(ui(text)) > max) {
			text = text.substring(0, text.length() - 1);
		}
		return text;
	}

	private int cellX(int i) {
		return left() + 8 + (i % 2) * (CELL_W + 4);
	}

	private int cellY(int i) {
		return top() + 60 + (i / 2 - scroll) * ROW;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) return super.mouseClicked(event, doubleClick);
		if (inside(event.x(), event.y(), left() + WIDTH - 30, top() + 9, 18, 18)) {
			minecraft.setScreen(new HighlighterScreen(this));
			return true;
		}
		if (inside(event.x(), event.y(), left() + WIDTH - SWITCH_X, top() + 10, SWITCH_W, 16)) {
			Config.get().highlighter = !Config.get().highlighter;
			return true;
		}
		int end = Math.min(shown.size(), (scroll + visibleRows()) * 2);
		for (int i = scroll * 2; i < end; i++) {
			if (inside(event.x(), event.y(), cellX(i), cellY(i), CELL_W, ROW - 2)) {
				String id = shown.get(i).id();
				if (!Config.get().targets.remove(id)) Config.get().targets.add(id);
				loaded = Highlighter.loadedCount();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		int max = Math.max(0, (shown.size() + 1) / 2 - visibleRows());
		scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, max);
		return true;
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
