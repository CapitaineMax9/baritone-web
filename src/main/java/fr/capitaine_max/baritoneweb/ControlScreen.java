package fr.capitaine_max.baritoneweb;

import fr.capitaine_max.baritoneweb.CommandBuilder.ExploreMode;
import fr.capitaine_max.baritoneweb.CommandBuilder.FollowMode;
import fr.capitaine_max.baritoneweb.CommandBuilder.GotoMode;
import fr.capitaine_max.baritoneweb.CommandBuilder.Ore;
import fr.capitaine_max.baritoneweb.CommandBuilder.Wood;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Menu en jeu (touche B) : état en direct, mêmes onglets que la page web, réglages et Stop.
 * Appelle {@link BaritoneBridge} directement, sans passer par le serveur web.
 * Ne met pas le jeu en pause.
 */
public class ControlScreen extends Screen {
	// Couleurs ARGB (palette des textes Minecraft)
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFFAAAAAA;
	private static final int GREEN = 0xFF55FF55;
	private static final int RED = 0xFFFF5555;
	private static final int YELLOW = 0xFFFFFF55;
	private static final int GOLD = 0xFFFFAA00;
	private static final int AQUA = 0xFF55FFFF;
	private static final int PANEL = 0xB0101010;

	private static final int MARGIN = 8;
	private static final int MAX_CONTENT_WIDTH = 460;
	private static final int TABS_Y = 53;
	private static final int TAB_HEIGHT = 18;
	/** Deux lignes d'onglets (10 onglets ne tiennent pas sur une ligne). */
	private static final int CONTENT_Y = TABS_Y + 2 * (TAB_HEIGHT + 2) + 4;
	private static final int WAYPOINTS_PER_PAGE = 2;
	private static final int BOX_HEIGHT = 16;
	private static final int BUTTON_HEIGHT = 20;
	private static final int MESSAGE_TICKS = 100; // 5 secondes

	/** Onglets, dans le même ordre que la page web. */
	private enum Tab {
		GOTO("Aller à", "Go to"), MINE("Miner", "Mine"), WOOD("Bûcheron", "Lumberjack"), FARM("Farm", "Farm"),
		FOLLOW("Suivre", "Follow"), EXPLORE("Explorer", "Explore"), BUILD("Construire", "Build"),
		FAVORITES("Favoris", "Waypoints"), COMMAND("Commande", "Command"), SETTINGS("Réglages", "Settings");

		final String fr;
		final String en;

		Tab(String fr, String en) {
			this.fr = fr;
			this.en = en;
		}

		String label() {
			return Texts.tr(fr, en);
		}
	}

	/** Ce qui est saisi : gardé entre deux ouvertures du menu. */
	private static final class State {
		Tab tab = Tab.GOTO;
		GotoMode gotoMode = GotoMode.XYZ;
		FollowMode followMode = FollowMode.PLAYER;
		ExploreMode exploreMode = ExploreMode.EXPLORE;
		final Map<String, String> fields = new HashMap<>();
		final Set<Ore> ores = EnumSet.noneOf(Ore.class);
		final Set<Wood> woods = EnumSet.noneOf(Wood.class);
		int waypointPage = 0;
		int settingsPage = 0;

		State() {
			for (Ore ore : Ore.values()) {
				if (ore.checkedByDefault) {
					ores.add(ore);
				}
			}
			for (Wood wood : Wood.values()) {
				if (wood.checkedByDefault) {
					woods.add(wood);
				}
			}
		}

		String get(String key) {
			return fields.getOrDefault(key, "");
		}
	}

	private static final State STATE = new State();

	/** Texte posé au-dessus d'un champ. */
	private record Label(int x, int y, String text) {
	}

	private final List<Label> labels = new ArrayList<>();
	private final List<Button> positionButtons = new ArrayList<>();
	private int left;
	private int contentWidth;

	private String message;
	private int messageColor;
	private int messageTicks;

	public ControlScreen() {
		super(Component.literal("Baritone Web"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ----- Construction des widgets -----

	@Override
	protected void init() {
		labels.clear();
		positionButtons.clear();
		contentWidth = Math.min(width - 2 * MARGIN, MAX_CONTENT_WIDTH);
		left = (width - contentWidth) / 2;

		addTabs();
		switch (STATE.tab) {
			case GOTO -> initGoto();
			case MINE -> initMine();
			case WOOD -> initWood();
			case FARM -> initFarm();
			case FOLLOW -> initFollow();
			case EXPLORE -> initExplore();
			case BUILD -> initBuild();
			case FAVORITES -> initFavorites();
			case COMMAND -> initCommand();
			case SETTINGS -> initSettings();
		}

		int bottom = height - BUTTON_HEIGHT - 4;
		addRenderableWidget(Button.builder(Component.literal(Texts.tr("Fermer", "Close")), b -> onClose())
				.bounds(left, bottom, 70, BUTTON_HEIGHT).build());
		addRenderableWidget(Button.builder(Component.literal(Texts.tr("Téléphone", "Phone")), b -> minecraft.gui.setScreen(new PhoneScreen(this)))
				.bounds(left + 74, bottom, 80, BUTTON_HEIGHT)
				.tooltip(Tooltip.create(Component.literal(Texts.tr("Accès téléphone : QR code et nouveau code d'accès", "Phone access: QR code and new access code"))))
				.build());
		addRenderableWidget(Button.builder(
						Component.literal("STOP").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
						b -> run(BaritoneBridge.stop(), Texts.tr("Baritone arrêté", "Baritone stopped")))
				.bounds(left + contentWidth - 90, bottom, 90, BUTTON_HEIGHT)
				.tooltip(Tooltip.create(Component.literal(Texts.tr("Arrêter tout ce que fait Baritone", "Stop everything Baritone is doing"))))
				.build());
		updatePositionButtons();
	}

	/** Onglets sur deux lignes ; sur chaque ligne, chaque onglet est aussi large que son texte. */
	private void addTabs() {
		Tab[] tabs = Tab.values();
		int perRow = (tabs.length + 1) / 2;
		for (int row = 0; row * perRow < tabs.length; row++) {
			int from = row * perRow;
			int to = Math.min(tabs.length, from + perRow);
			addTabRow(tabs, from, to, TABS_Y + row * (TAB_HEIGHT + 2));
		}
	}

	private void addTabRow(Tab[] tabs, int from, int to, int y) {
		int gap = 2;
		int count = to - from;
		int[] natural = new int[count];
		int totalNatural = 0;
		for (int i = 0; i < count; i++) {
			natural[i] = font.width(tabs[from + i].label()) + 12;
			totalNatural += natural[i];
		}
		int available = contentWidth - gap * (count - 1);
		int x = left;
		for (int i = 0; i < count; i++) {
			Tab tab = tabs[from + i];
			// Dernier onglet : prend le reste, pour finir pile au bord du panneau
			int w = i == count - 1 ? left + contentWidth - x : natural[i] * available / totalNatural;
			Button button = Button.builder(Component.literal(tab.label()), b -> {
						STATE.tab = tab;
						rebuildWidgets();
					})
					.bounds(x, y, w, TAB_HEIGHT).build();
			button.active = STATE.tab != tab; // l'onglet ouvert est grisé
			addRenderableWidget(button);
			x += w + gap;
		}
	}

	private void initGoto() {
		int y = CONTENT_Y;
		GotoMode[] modes = GotoMode.values();
		int w = (contentWidth - (modes.length - 1) * 4) / modes.length;
		for (int i = 0; i < modes.length; i++) {
			GotoMode mode = modes[i];
			Button button = Button.builder(Component.literal(mode.label()), b -> {
				STATE.gotoMode = mode;
				rebuildWidgets();
			}).bounds(left + i * (w + 4), y, w, 18).build();
			button.active = STATE.gotoMode != mode;
			addRenderableWidget(button);
		}
		y += 24;
		if (STATE.gotoMode == GotoMode.SURFACE) {
			labels.add(new Label(left, y, Texts.tr("Remonte à la surface (ou au plus haut espace libre) : pour sortir d'une grotte.", "Goes up to the surface (or the highest open space): to get out of a cave.")));
			actionButton(Texts.tr("Remonter", "Go up"), left, y + 14, () -> CommandBuilder.goTo(GotoMode.SURFACE, "", "", "", ""));
			return;
		}
		if (STATE.gotoMode == GotoMode.ELYTRA) {
			field("goto.x", "X", left, y, 70, 10, null);
			field("goto.z", "Z", left + 76, y, 70, 10, null);
			actionButton(Texts.tr("Voler", "Fly"), left + 152, y + 9, () -> CommandBuilder.goTo(GotoMode.ELYTRA,
					STATE.get("goto.x"), "", STATE.get("goto.z"), ""));
			labels.add(new Label(left, y + 32, Texts.tr("Vol longue distance (surtout le Nether) : élytres + fusées.", "Long-distance flight (mostly the Nether): elytra + fireworks.")));
			labels.add(new Label(left, y + 43, Texts.tr("1re fois : lis l'avertissement de Baritone dans le chat, puis", "First time: read Baritone's warning in the chat, then")));
			labels.add(new Label(left, y + 54, Texts.tr("accepte-le avec #set elytraTermsAccepted true (onglet Commande).", "accept it with #set elytraTermsAccepted true (Command tab).")));
			return;
		}
		if (STATE.gotoMode == GotoMode.BLOCK) {
			field("goto.block", Texts.tr("Bloc (le plus proche)", "Block (nearest)"), left, y, 200, 100, "crafting_table");
		} else {
			int x = left;
			for (String axis : new String[]{"x", "y", "z"}) {
				boolean shown = switch (STATE.gotoMode) {
					case XYZ -> true;
					case XZ -> !axis.equals("y");
					default -> axis.equals("y");
				};
				if (shown) {
					field("goto." + axis, axis.toUpperCase(Locale.ROOT), x, y, 70, 10, null);
					x += 76;
				}
			}
		}
		y += 32;
		positionButton(left, y, () -> {
			StatusReader.Snapshot s = StatusReader.snapshot();
			STATE.fields.put("goto.x", blockCoord(s.x()));
			STATE.fields.put("goto.y", blockCoord(s.y()));
			STATE.fields.put("goto.z", blockCoord(s.z()));
		});
		actionButton(Texts.tr("Y aller", "Go"), left + 96, y, () -> CommandBuilder.goTo(STATE.gotoMode,
				STATE.get("goto.x"), STATE.get("goto.y"), STATE.get("goto.z"), STATE.get("goto.block")));
	}

	private void initMine() {
		Ore[] ores = Ore.values();
		int columns = 4; // 5 colonnes : « Débris antiques » dépassait du panneau
		int colWidth = contentWidth / columns;
		for (int i = 0; i < ores.length; i++) {
			Ore ore = ores[i];
			int x = left + (i % columns) * colWidth;
			int y = CONTENT_Y + (i / columns) * 20;
			addRenderableWidget(Checkbox.builder(Component.literal(ore.label()), font)
					.pos(x, y)
					.maxWidth(colWidth - 4)
					.selected(STATE.ores.contains(ore))
					.tooltip(Tooltip.create(Component.literal(ore.ids)))
					.onValueChange((box, checked) -> {
						if (checked) {
							STATE.ores.add(ore);
						} else {
							STATE.ores.remove(ore);
						}
					})
					.build());
		}
		int y = CONTENT_Y + 64;
		field("mine.quantity", Texts.tr("Quantité (vide = sans limite)", "Amount (empty = no limit)"), left, y, 70, 6, "64");
		actionButton(Texts.tr("Miner", "Mine"), left + 80, y + 9, () -> CommandBuilder.mine(STATE.ores, STATE.get("mine.quantity")));
	}

	private void initWood() {
		Wood[] woods = Wood.values();
		int columns = 4;
		int colWidth = contentWidth / columns;
		for (int i = 0; i < woods.length; i++) {
			Wood wood = woods[i];
			int x = left + (i % columns) * colWidth;
			int y = CONTENT_Y + (i / columns) * 20;
			addRenderableWidget(Checkbox.builder(Component.literal(wood.label()), font)
					.pos(x, y)
					.maxWidth(colWidth - 4)
					.selected(STATE.woods.contains(wood))
					.tooltip(Tooltip.create(Component.literal(wood.ids)))
					.onValueChange((box, checked) -> {
						if (checked) {
							STATE.woods.add(wood);
						} else {
							STATE.woods.remove(wood);
						}
					})
					.build());
		}
		int y = CONTENT_Y + 64;
		field("wood.quantity", Texts.tr("Quantité (vide = sans limite)", "Amount (empty = no limit)"), left, y, 70, 6, "64");
		actionButton(Texts.tr("Couper", "Chop"), left + 80, y + 9, () -> CommandBuilder.chop(STATE.woods, STATE.get("wood.quantity")));
	}

	private void initFarm() {
		field("farm.radius", Texts.tr("Rayon en blocs (vide = partout)", "Radius in blocks (empty = everywhere)"), left, CONTENT_Y, 70, 6, "30");
		actionButton(Texts.tr("Farmer", "Farm"), left + 80, CONTENT_Y + 9, () -> CommandBuilder.farm(STATE.get("farm.radius")));
	}

	private void initFollow() {
		int y = CONTENT_Y;
		FollowMode[] modes = FollowMode.values();
		int w = (contentWidth - 3 * 4) / 4;
		for (int i = 0; i < modes.length; i++) {
			FollowMode mode = modes[i];
			Button button = Button.builder(Component.literal(mode.label()), b -> {
				STATE.followMode = mode;
				rebuildWidgets();
			}).bounds(left + i * (w + 4), y, w, 18).build();
			button.active = STATE.followMode != mode;
			addRenderableWidget(button);
		}
		y += 24;
		if (STATE.followMode == FollowMode.PLAYER) {
			field("follow.players", Texts.tr("Pseudo(s), séparés par des espaces", "Player name(s), separated by spaces"), left, y, 220, 100, "Steve Alex");
		} else if (STATE.followMode == FollowMode.ENTITY) {
			field("follow.entities", Texts.tr("Type(s) d'entité, séparés par des espaces", "Entity type(s), separated by spaces"), left, y, 220, 100, "cow");
		}
		int buttonY = (STATE.followMode == FollowMode.PLAYER || STATE.followMode == FollowMode.ENTITY) ? y + 32 : y;
		actionButton(Texts.tr("Suivre", "Follow"), left, buttonY, () -> CommandBuilder.follow(STATE.followMode,
				STATE.get("follow.players"), STATE.get("follow.entities")));
	}

	private void initExplore() {
		int y = CONTENT_Y;
		ExploreMode[] modes = ExploreMode.values();
		for (int i = 0; i < modes.length; i++) {
			ExploreMode mode = modes[i];
			Button button = Button.builder(Component.literal(mode.label()), b -> {
				STATE.exploreMode = mode;
				rebuildWidgets();
			}).bounds(left + i * 84, y, 80, 18).build();
			button.active = STATE.exploreMode != mode;
			addRenderableWidget(button);
		}
		y += 24;
		if (STATE.exploreMode == ExploreMode.TUNNEL) {
			labels.add(new Label(left, y, Texts.tr("Creuse tout droit, dans la direction où regarde ton personnage.", "Digs straight ahead, in the direction your character is facing.")));
			y += 12;
			field("tunnel.h", Texts.tr("Hauteur", "Height"), left, y, 56, 3, "2");
			field("tunnel.w", Texts.tr("Largeur", "Width"), left + 62, y, 56, 3, "1");
			field("tunnel.d", Texts.tr("Longueur", "Length"), left + 124, y, 56, 4, "50");
			actionButton(Texts.tr("Creuser", "Dig"), left + 190, y + 9, () -> CommandBuilder.tunnel(
					STATE.get("tunnel.h"), STATE.get("tunnel.w"), STATE.get("tunnel.d")));
			labels.add(new Label(left, y + 32, Texts.tr("Tailles vides = tunnel de 1×2 sans fin.", "Empty sizes = endless 1×2 tunnel.")));
			return;
		}
		labels.add(new Label(left, y, Texts.tr("Point de départ facultatif :", "Optional starting point:")));
		y += 12;
		field("explore.x", "X", left, y, 70, 10, null);
		field("explore.z", "Z", left + 76, y, 70, 10, null);
		y += 32;
		positionButton(left, y, () -> {
			StatusReader.Snapshot s = StatusReader.snapshot();
			STATE.fields.put("explore.x", blockCoord(s.x()));
			STATE.fields.put("explore.z", blockCoord(s.z()));
		});
		actionButton(Texts.tr("Explorer", "Explore"), left + 96, y, () -> CommandBuilder.explore(STATE.get("explore.x"), STATE.get("explore.z")));
	}

	private void initBuild() {
		int y = CONTENT_Y;
		field("build.file", Texts.tr("Fichier (.minecraft/schematics)", "File (.minecraft/schematics)"), left, y, 160, 100, "maison");
		int x = left + 170;
		for (String axis : new String[]{"x", "y", "z"}) {
			field("build." + axis, axis.toUpperCase(Locale.ROOT), x, y, 56, 10, null);
			x += 62;
		}
		y += 32;
		positionButton(left, y, () -> {
			StatusReader.Snapshot s = StatusReader.snapshot();
			STATE.fields.put("build.x", blockCoord(s.x()));
			STATE.fields.put("build.y", blockCoord(s.y()));
			STATE.fields.put("build.z", blockCoord(s.z()));
		});
		actionButton(Texts.tr("Construire", "Build"), left + 96, y, () -> CommandBuilder.build(STATE.get("build.file"),
				STATE.get("build.x"), STATE.get("build.y"), STATE.get("build.z")));
	}

	/** Favoris : retours rapides, enregistrement, liste paginée avec « Aller » et « ✕ ». */
	private void initFavorites() {
		int y = CONTENT_Y;
		addRenderableWidget(Button.builder(Component.literal(Texts.tr("Rentrer à la maison", "Go home")),
				b -> runWaypoint(new Waypoints.Request(Waypoints.Action.RENTRER, null, null), Texts.tr("En route vers la maison", "Heading home")))
				.bounds(left, y, 120, BUTTON_HEIGHT).build());
		addRenderableWidget(Button.builder(Component.literal(Texts.tr("Retour à ma mort", "Back to my death")),
				b -> runWaypoint(new Waypoints.Request(Waypoints.Action.RETOUR_MORT, null, null), Texts.tr("En route vers ta dernière mort", "Heading to your last death")))
				.bounds(left + 124, y, 110, BUTTON_HEIGHT).build());

		List<Waypoints.Info> waypoints;
		try {
			waypoints = BaritoneBridge.readWaypoints();
		} catch (Throwable t) {
			BaritoneWebMod.LOGGER.error("Baritone Web : lecture des favoris impossible", t);
			waypoints = List.of();
		}
		int pages = Math.max(1, (waypoints.size() + WAYPOINTS_PER_PAGE - 1) / WAYPOINTS_PER_PAGE);
		STATE.waypointPage = Math.min(STATE.waypointPage, pages - 1);
		Button previous = Button.builder(Component.literal("◀"), b -> {
			STATE.waypointPage--;
			rebuildWidgets();
		}).bounds(left + contentWidth - 44, y, 20, BUTTON_HEIGHT).build();
		previous.active = STATE.waypointPage > 0;
		Button next = Button.builder(Component.literal("▶"), b -> {
			STATE.waypointPage++;
			rebuildWidgets();
		}).bounds(left + contentWidth - 20, y, 20, BUTTON_HEIGHT).build();
		next.active = STATE.waypointPage < pages - 1;
		addRenderableWidget(previous);
		addRenderableWidget(next);
		if (waypoints.size() > WAYPOINTS_PER_PAGE) {
			labels.add(new Label(left + contentWidth - 44 - 30, y + 6, (STATE.waypointPage + 1) + "/" + pages));
		}

		y += 24;
		EditBox name = new EditBox(font, left, y + 2, 150, BOX_HEIGHT, Component.literal(Texts.tr("Nom du favori", "Waypoint name")));
		name.setMaxLength(Waypoints.MAX_NAME_LENGTH);
		name.setValue(STATE.get("fav.name"));
		name.setHint(Component.literal(Texts.tr("Nom du favori", "Waypoint name")).withStyle(ChatFormatting.DARK_GRAY));
		name.setResponder(value -> STATE.fields.put("fav.name", value));
		addRenderableWidget(name);
		Button save = Button.builder(Component.literal(Texts.tr("Enregistrer ici", "Save here")), b -> {
			String clean = Waypoints.cleanName(STATE.get("fav.name"));
			if (clean == null) {
				showMessage(Texts.tr("Nom invalide : 1 à ", "Invalid name: 1 to ") + Waypoints.MAX_NAME_LENGTH + Texts.tr(" lettres, chiffres, espaces, _ ' -", " letters, digits, spaces, _ ' -"), RED);
				return;
			}
			STATE.fields.put("fav.name", "");
			runWaypoint(new Waypoints.Request(Waypoints.Action.ENREGISTRER, clean, null), Texts.tr("Favori « ", "Waypoint \"") + clean + Texts.tr(" » enregistré", "\" saved"));
		}).bounds(left + 154, y, 90, BUTTON_HEIGHT).build();
		Button home = Button.builder(Component.literal(Texts.tr("Maison ici", "Home here")),
				b -> runWaypoint(new Waypoints.Request(Waypoints.Action.MAISON_ICI, null, null), Texts.tr("Maison enregistrée ici", "Home saved here")))
				.bounds(left + 248, y, 70, BUTTON_HEIGHT).build();
		positionButtons.add(save);
		positionButtons.add(home);
		addRenderableWidget(save);
		addRenderableWidget(home);

		y += 26;
		if (waypoints.isEmpty()) {
			labels.add(new Label(left, y + 4, Texts.tr("Aucun favori pour l'instant.", "No waypoints yet.")));
			return;
		}
		StatusReader.Snapshot s = StatusReader.snapshot();
		int first = STATE.waypointPage * WAYPOINTS_PER_PAGE;
		for (int i = first; i < Math.min(waypoints.size(), first + WAYPOINTS_PER_PAGE); i++) {
			Waypoints.Info w = waypoints.get(i);
			String text = (w.type() == Waypoints.Type.FAVORI ? w.displayName() : w.type().label())
					+ "  X " + w.x() + " Y " + w.y() + " Z " + w.z()
					+ "  (" + Math.round(Waypoints.distance(w, s.x(), s.y(), s.z())) + Texts.tr(" blocs)", " blocks)");
			labels.add(new Label(left, y + 5, font.plainSubstrByWidth(text, contentWidth - 84)));
			addRenderableWidget(Button.builder(Component.literal(Texts.tr("Aller", "Go")),
					b -> runWaypoint(new Waypoints.Request(Waypoints.Action.ALLER, null, w.id()), Texts.tr("En route vers « ", "Heading to \"") + w.displayName() + Texts.tr(" »", "\"")))
					.bounds(left + contentWidth - 78, y, 54, BUTTON_HEIGHT).build());
			addRenderableWidget(Button.builder(Component.literal("✕"),
					b -> runWaypoint(new Waypoints.Request(Waypoints.Action.SUPPRIMER, null, w.id()), Texts.tr("Favori supprimé", "Waypoint deleted")))
					.bounds(left + contentWidth - 20, y, 20, BUTTON_HEIGHT)
					.tooltip(Tooltip.create(Component.literal(Texts.tr("Supprimer « ", "Delete \"") + w.displayName() + Texts.tr(" »", "\""))))
					.build());
			y += 22;
		}
	}

	/** Commande libre + les 3 dernières commandes (cliquer = la remettre dans le champ, ↻ = la relancer). */
	private void initCommand() {
		int y = CONTENT_Y;
		labels.add(new Label(left, y, Texts.tr("N'importe quelle commande Baritone (avec ou sans #) :", "Any Baritone command (with or without #):")));
		EditBox box = new EditBox(font, left, y + 12, contentWidth - 96, BOX_HEIGHT, Component.literal("Commande"));
		box.setMaxLength(CommandValidator.MAX_LENGTH);
		box.setValue(STATE.get("cmd.text"));
		box.setHint(Component.literal("#mine 32 iron_ore").withStyle(ChatFormatting.DARK_GRAY));
		box.setResponder(value -> STATE.fields.put("cmd.text", value));
		addRenderableWidget(box);
		actionButton(Texts.tr("Envoyer", "Send"), left + contentWidth - 90, y + 10, () -> CommandBuilder.free(STATE.get("cmd.text")));

		y += 34;
		List<String> history = CommandHistory.instance().list();
		labels.add(new Label(left, y, history.isEmpty() ? Texts.tr("Aucune commande envoyée avec Baritone Web pour l'instant.", "No command sent with Baritone Web yet.") : Texts.tr("Dernières commandes :", "Recent commands:")));
		y += 11;
		for (int i = 0; i < Math.min(3, history.size()); i++) {
			String command = history.get(i);
			addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth("#" + command, contentWidth - 40)), b -> {
						STATE.fields.put("cmd.text", "#" + command);
						rebuildWidgets();
					})
					.bounds(left, y, contentWidth - 24, BUTTON_HEIGHT)
					.tooltip(Tooltip.create(Component.literal(Texts.tr("Remettre « #", "Put \"#") + command + Texts.tr(" » dans le champ", "\" back in the field"))))
					.build());
			addRenderableWidget(Button.builder(Component.literal("↻"),
							b -> run(BaritoneBridge.executeCommand(command), Texts.tr("Envoyé : #", "Sent: #") + command))
					.bounds(left + contentWidth - 20, y, 20, BUTTON_HEIGHT)
					.tooltip(Tooltip.create(Component.literal(Texts.tr("Relancer « #", "Run again \"#") + command + Texts.tr(" »", "\""))))
					.build());
			y += 22;
		}
	}

	private void runWaypoint(Waypoints.Request request, String okMessage) {
		run(BaritoneBridge.waypointAction(request), okMessage);
	}

	private void initSettings() {
		Map<String, Boolean> values;
		try {
			values = BaritoneBridge.readSettingsNow();
		} catch (Throwable t) {
			BaritoneWebMod.LOGGER.error("Baritone Web : lecture des réglages impossible", t);
			labels.add(new Label(left, CONTENT_Y, Texts.tr("Réglages indisponibles (Baritone absent ?)", "Settings unavailable (Baritone missing?)")));
			return;
		}
		int columns = 3;
		int perPage = 9; // 3 lignes de 3 : tient au-dessus des boutons du bas
		int w = (contentWidth - 6 * (columns - 1)) / columns;
		List<ToggleSettings.Entry> all = ToggleSettings.ALL;
		int pages = (all.size() + perPage - 1) / perPage;
		STATE.settingsPage = Math.max(0, Math.min(STATE.settingsPage, pages - 1));
		int first = STATE.settingsPage * perPage;
		List<ToggleSettings.Entry> entries = all.subList(first, Math.min(all.size(), first + perPage));
		if (pages > 1) {
			int pagerY = CONTENT_Y + 3 * 24;
			Button previous = Button.builder(Component.literal("◀"), b -> {
				STATE.settingsPage--;
				rebuildWidgets();
			}).bounds(left + contentWidth - 44, pagerY, 20, BUTTON_HEIGHT).build();
			previous.active = STATE.settingsPage > 0;
			Button next = Button.builder(Component.literal("▶"), b -> {
				STATE.settingsPage++;
				rebuildWidgets();
			}).bounds(left + contentWidth - 20, pagerY, 20, BUTTON_HEIGHT).build();
			next.active = STATE.settingsPage < pages - 1;
			addRenderableWidget(previous);
			addRenderableWidget(next);
			// Groupes de la page affichée (ex. « Déplacements, Minage et outils »)
			String groups = String.join(", ", entries.stream().map(ToggleSettings.Entry::displayGroup).distinct().toList());
			labels.add(new Label(left, pagerY + 6, (STATE.settingsPage + 1) + "/" + pages + Texts.tr(" : ", ": ") + groups));
		}
		for (int i = 0; i < entries.size(); i++) {
			ToggleSettings.Entry entry = entries.get(i);
			boolean value = Boolean.TRUE.equals(values.get(entry.key()));
			Component text = Component.literal(entry.displayShortLabel() + Texts.tr(" : ", ": "))
					.append(Component.literal(value ? Texts.tr("Oui", "Yes") : Texts.tr("Non", "No"))
							.withStyle(value ? ChatFormatting.GREEN : ChatFormatting.RED));
			int x = left + (i % columns) * (w + 6);
			int y = CONTENT_Y + (i / columns) * 24;
			addRenderableWidget(Button.builder(text, b -> {
						b.active = false;
						run(BaritoneBridge.updateSettings(Map.of(entry.key(), !value)),
								entry.displayShortLabel() + Texts.tr(" : ", ": ") + (!value ? Texts.tr("Oui", "Yes") : Texts.tr("Non", "No")));
					})
					.bounds(x, y, w, BUTTON_HEIGHT)
					.tooltip(Tooltip.create(Component.literal(entry.displayLabel())))
					.build());
		}
	}

	// ----- Petits outils de construction -----

	/** Champ de saisie avec son libellé au-dessus ; sa valeur est gardée dans STATE. */
	private void field(String key, String label, int x, int y, int w, int maxLength, String hint) {
		labels.add(new Label(x, y, label));
		EditBox box = new EditBox(font, x, y + 10, w, BOX_HEIGHT, Component.literal(label));
		box.setMaxLength(maxLength);
		box.setValue(STATE.get(key));
		if (hint != null) {
			box.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
		}
		box.setResponder(value -> STATE.fields.put(key, value));
		addRenderableWidget(box);
	}

	private void positionButton(int x, int y, Runnable fill) {
		Button button = Button.builder(Component.literal(Texts.tr("Ma position", "My position")), b -> {
			fill.run();
			rebuildWidgets();
		}).bounds(x, y, 90, BUTTON_HEIGHT).build();
		positionButtons.add(button);
		addRenderableWidget(button);
	}

	private void actionButton(String text, int x, int y, Supplier<CommandBuilder.Result> builder) {
		addRenderableWidget(Button.builder(Component.literal(text), b -> {
			CommandBuilder.Result result = builder.get();
			if (!result.isOk()) {
				showMessage(result.error(), RED);
				return;
			}
			run(executeAll(result.commands()), Texts.tr("Envoyé : #", "Sent: #") + result.command());
		}).bounds(x, y, 90, BUTTON_HEIGHT).build());
	}

	/** Envoie les commandes l'une après l'autre ; s'arrête à la première refusée. */
	private static CompletableFuture<ActionResult> executeAll(List<String> commands) {
		CompletableFuture<ActionResult> chain = CompletableFuture.completedFuture(ActionResult.ok());
		for (String command : commands) {
			chain = chain.thenCompose(previous -> previous.success()
					? BaritoneBridge.executeCommand(command) : CompletableFuture.completedFuture(previous));
		}
		return chain;
	}

	/** Lance une action Baritone et affiche son résultat. */
	private void run(CompletableFuture<ActionResult> action, String okMessage) {
		action.thenAccept(result -> minecraft.execute(() -> {
			if (result.success() && result.message() != null) {
				showMessage("⚠ " + result.message(), YELLOW); // réussi, avec un avertissement
			} else if (result.success()) {
				showMessage("✔ " + okMessage, GREEN);
			} else {
				showMessage(result.message(), RED);
			}
			if ((STATE.tab == Tab.SETTINGS || STATE.tab == Tab.FAVORITES || STATE.tab == Tab.COMMAND)
					&& minecraft.gui.screen() == this) {
				rebuildWidgets(); // relit les réglages ou les favoris
			}
		}));
	}

	private void showMessage(String text, int color) {
		message = text;
		messageColor = color;
		messageTicks = MESSAGE_TICKS;
	}

	private static String blockCoord(double value) {
		return Long.toString((long) Math.floor(value));
	}

	private void updatePositionButtons() {
		boolean inGame = StatusReader.snapshot().connected();
		for (Button button : positionButtons) {
			button.active = inGame;
		}
	}

	@Override
	public void tick() {
		super.tick();
		updatePositionButtons();
		if (messageTicks > 0 && --messageTicks == 0) {
			message = null;
		}
	}

	// ----- Dessin -----

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		// Panneau sombre derrière le menu : le monde reste visible sur les côtés
		graphics.fill(left - 6, 2, left + contentWidth + 6, height - 2, PANEL);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		graphics.centeredText(font, Component.literal("Baritone Web").withStyle(ChatFormatting.BOLD), width / 2, 6, GOLD);
		drawStatus(graphics);
		for (Label label : labels) {
			graphics.text(font, label.text(), label.x(), label.y(), GRAY, true);
		}
		drawPreview(graphics);
		if (message != null) {
			// Résultat de la dernière action, au-dessus de l'aperçu de la commande
			int y = height - BUTTON_HEIGHT - 4 - 26;
			graphics.text(font, font.plainSubstrByWidth(message, contentWidth), left, y, messageColor, true);
		}
	}

	/** Deux lignes d'état sous le titre (mêmes infos que la page web). */
	private void drawStatus(GuiGraphicsExtractor graphics) {
		StatusReader.Snapshot s = StatusReader.snapshot();
		int y1 = 18;
		int y2 = 29;
		if (!s.connected()) {
			segments(graphics, y1, Texts.tr("● Pas en partie", "● Not in a world"), YELLOW);
			return;
		}
		segments(graphics, y1,
				Texts.tr("● Connecté   ", "● Connected   "), GREEN,
				"X " + blockCoord(s.x()) + " Y " + blockCoord(s.y()) + " Z " + blockCoord(s.z()) + "   ", WHITE,
				Texts.tr("Vie ", "Health "), GRAY, format(s.health()) + "/20   ", RED,
				Texts.tr("Faim ", "Food "), GRAY, s.food() + "/20", GOLD);
		BaritoneState b = s.baritone();
		String baritone = b.active() ? Texts.tr("Actif", "Active") + (b.process() != null ? " — " + b.process() : "") : Texts.tr("Au repos", "Idle");
		segments(graphics, y2,
				"Baritone ", GRAY, baritone + "   ", b.active() ? GREEN : GRAY,
				Texts.tr("Objectif ", "Goal "), GRAY, b.goal() != null ? b.goal() : "—", AQUA);

		// Ligne 3 : barre de progression + temps restant, puis inventaire
		int y3 = 40;
		String label = Texts.tr("Progression ", "Progress ");
		graphics.text(font, label, left, y3, GRAY, true);
		int barX = left + font.width(label);
		int barWidth = 60;
		graphics.fill(barX, y3, barX + barWidth, y3 + 7, 0xFF111111);
		if (s.progress() != null) {
			graphics.fill(barX + 1, y3 + 1, barX + 1 + (int) Math.round((barWidth - 2) * s.progress()), y3 + 6, 0xFF7EF52A);
		}
		Integer eta = s.etaSeconds();
		int x = barX + barWidth + 6;
		String time = eta != null ? "≈ " + ProgressTracker.formatDuration(eta) + "   " : "—   ";
		graphics.text(font, time, x, y3, WHITE, true);
		x += font.width(time);
		boolean full = s.freeSlots() == 0;
		graphics.text(font, Texts.tr("Inventaire ", "Inventory "), x, y3, GRAY, true);
		x += font.width(Texts.tr("Inventaire ", "Inventory "));
		graphics.text(font, full ? Texts.tr("Plein !", "Full!") : s.freeSlots() + "/" + s.totalSlots() + Texts.tr(" libres", " free"), x, y3, full ? RED : WHITE, true);
	}

	/** Écrit des morceaux de texte colorés à la suite, coupés à la largeur du panneau. */
	private void segments(GuiGraphicsExtractor graphics, int y, Object... textAndColors) {
		int x = left;
		int end = left + contentWidth;
		for (int i = 0; i < textAndColors.length; i += 2) {
			String text = (String) textAndColors[i];
			int color = (Integer) textAndColors[i + 1];
			String fitted = font.plainSubstrByWidth(text, end - x);
			graphics.text(font, fitted, x, y, color, true);
			x += font.width(fitted);
			if (fitted.length() < text.length()) {
				return;
			}
		}
	}

	/** Aperçu de la commande (ou de l'erreur de saisie) au-dessus des boutons du bas. */
	private void drawPreview(GuiGraphicsExtractor graphics) {
		CommandBuilder.Result result = switch (STATE.tab) {
			case GOTO -> CommandBuilder.goTo(STATE.gotoMode, STATE.get("goto.x"), STATE.get("goto.y"),
					STATE.get("goto.z"), STATE.get("goto.block"));
			case MINE -> CommandBuilder.mine(STATE.ores, STATE.get("mine.quantity"));
			case WOOD -> CommandBuilder.chop(STATE.woods, STATE.get("wood.quantity"));
			case FARM -> CommandBuilder.farm(STATE.get("farm.radius"));
			case FOLLOW -> CommandBuilder.follow(STATE.followMode, STATE.get("follow.players"), STATE.get("follow.entities"));
			case EXPLORE -> STATE.exploreMode == ExploreMode.TUNNEL
					? CommandBuilder.tunnel(STATE.get("tunnel.h"), STATE.get("tunnel.w"), STATE.get("tunnel.d"))
					: CommandBuilder.explore(STATE.get("explore.x"), STATE.get("explore.z"));
			case BUILD -> CommandBuilder.build(STATE.get("build.file"), STATE.get("build.x"),
					STATE.get("build.y"), STATE.get("build.z"));
			case COMMAND -> CommandBuilder.free(STATE.get("cmd.text"));
			case FAVORITES, SETTINGS -> null;
		};
		if (result == null) {
			return;
		}
		int y = height - BUTTON_HEIGHT - 4 - 14;
		if (result.isOk()) {
			segments(graphics, y, Texts.tr("Commande : ", "Command: "), GRAY, "#" + result.command(), AQUA);
		} else {
			segments(graphics, y, result.error(), GOLD);
		}
	}

	private static String format(float value) {
		return value == Math.floor(value) ? Integer.toString((int) value) : String.format(Locale.ROOT, "%.1f", value);
	}
}
