package fr.capitaine_max.baritoneweb;

import io.nayuki.qrcodegen.QrCode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Écran « Accès téléphone » : option pour écouter sur le Wi-Fi, QR code de la page
 * (IP locale du PC + code d'accès) et bouton « Nouveau code ».
 */
public class PhoneScreen extends Screen {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int BLACK = 0xFF000000;
	private static final int GRAY = 0xFFAAAAAA;
	private static final int GOLD = 0xFFFFAA00;
	private static final int RED = 0xFFFF5555;
	private static final int GREEN = 0xFF55FF55;
	private static final int AQUA = 0xFF55FFFF;
	private static final int PANEL = 0xB0101010;
	private static final int QUIET_ZONE = 2; // marge blanche autour du QR code, en modules

	private final Screen parent;
	private int panelLeft;
	private int panelWidth;

	private List<String> addresses = List.of();
	/** Adresse choisie (si le PC en a plusieurs). */
	private static int addressIndex = 0;
	private QrCode qr;
	private String url;
	private String error;

	public PhoneScreen(Screen parent) {
		super(Component.literal("Accès téléphone"));
		this.parent = parent;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		panelWidth = Math.min(width - 16, 420);
		panelLeft = (width - panelWidth) / 2;
		refreshQr();

		boolean on = BaritoneWebMod.isPhoneAccess();
		int y = 20;
		addRenderableWidget(Button.builder(Component.literal("Accès téléphone : ")
								.append(Component.literal(on ? "Oui" : "Non").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED)),
						b -> {
							BaritoneWebMod.setPhoneAccess(!on);
							rebuildWidgets();
						})
				.bounds(panelLeft, y, 200, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Oui : le mod écoute aussi sur ton réseau Wi-Fi (toujours protégé par le code). "
								+ "Non : seulement ce PC.")))
				.build());

		addRenderableWidget(Button.builder(Component.literal("Nouveau code"), b -> {
					BaritoneWebMod.regenerateToken();
					rebuildWidgets();
				})
				.bounds(panelLeft, y + 24, 110, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Crée un nouveau code d'accès : les pages déjà ouvertes (PC et téléphone) ne marcheront plus.")))
				.build());

		boolean keep = BaritoneWebMod.isKeepToken();
		addRenderableWidget(Button.builder(Component.literal("Garder le code : ")
								.append(Component.literal(keep ? "Oui" : "Non").withStyle(keep ? ChatFormatting.GREEN : ChatFormatting.RED)),
						b -> {
							BaritoneWebMod.setKeepToken(!keep);
							rebuildWidgets();
						})
				.bounds(panelLeft + 116, y + 24, 150, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Oui : le même code reste valable après avoir fermé le jeu, pour l'icône sur l'écran d'accueil "
								+ "du téléphone. Non : nouveau code à chaque lancement (plus sûr).")))
				.build());

		if (on && addresses.size() > 1) {
			addRenderableWidget(Button.builder(Component.literal("Autre adresse (" + (addressIndex + 1) + "/" + addresses.size() + ")"), b -> {
						addressIndex = (addressIndex + 1) % addresses.size();
						rebuildWidgets();
					})
					.bounds(panelLeft + 206, y, 140, 20)
					.tooltip(Tooltip.create(Component.literal("Le PC a plusieurs adresses : prends celle du même Wi-Fi que le téléphone.")))
					.build());
		}

		addRenderableWidget(Button.builder(Component.literal("Retour"), b -> onClose())
				.bounds(panelLeft, height - 24, 70, 20).build());
	}

	/** Calcule l'adresse de la page et son QR code. */
	private void refreshQr() {
		qr = null;
		url = null;
		error = null;
		if (!BaritoneWebMod.isPhoneAccess()) {
			return;
		}
		if (!BaritoneWebMod.isWebServerRunning()) {
			error = "Serveur web arrêté (port " + WebServer.DEFAULT_PORT + " déjà utilisé ?)";
			return;
		}
		addresses = PhoneAccess.lanAddresses(HostValidator.readLocalIpv4Addresses());
		if (addresses.isEmpty()) {
			error = "Aucune adresse Wi-Fi trouvée : le PC est-il connecté à un réseau ?";
			return;
		}
		if (addressIndex >= addresses.size()) {
			addressIndex = 0;
		}
		url = PhoneAccess.url(addresses.get(addressIndex), WebServer.DEFAULT_PORT, BaritoneWebMod.token());
		qr = QrCode.encodeText(url, QrCode.Ecc.LOW);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		graphics.fill(panelLeft - 6, 2, panelLeft + panelWidth + 6, height - 2, PANEL);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		graphics.centeredText(font, Component.literal("Accès téléphone").withStyle(ChatFormatting.BOLD), width / 2, 6, GOLD);

		int top = 70;
		int bottom = height - 30;
		if (!BaritoneWebMod.isPhoneAccess()) {
			wrapped(graphics, "Active « Accès téléphone » pour afficher le QR code. Le mod écoutera alors aussi "
					+ "sur ton réseau Wi-Fi ; il reste protégé par le code d'accès.", top, GRAY);
			wrapped(graphics, "Le code change à chaque lancement du jeu et avec « Nouveau code ».", top + 34, GRAY);
			return;
		}
		if (error != null) {
			wrapped(graphics, error, top, RED);
			return;
		}

		// Instructions à gauche, QR code à droite (taille adaptée à la place disponible)
		int modules = qr.size + 2 * QUIET_ZONE;
		int available = Math.min(bottom - top, panelWidth / 2);
		int scale = Math.max(1, available / modules);
		int qrSize = modules * scale;
		int qrX = panelLeft + panelWidth - qrSize;
		int qrY = top;
		graphics.fill(qrX, qrY, qrX + qrSize, qrY + qrSize, WHITE);
		int origin = QUIET_ZONE * scale;
		for (int y = 0; y < qr.size; y++) {
			for (int x = 0; x < qr.size; x++) {
				if (qr.getModule(x, y)) {
					int px = qrX + origin + x * scale;
					int py = qrY + origin + y * scale;
					graphics.fill(px, py, px + scale, py + scale, BLACK);
				}
			}
		}

		int textWidth = panelWidth - qrSize - 12;
		int y = top;
		y = wrapped(graphics, "1. Mets le téléphone sur le même Wi-Fi que ce PC.", y, WHITE, textWidth) + 4;
		y = wrapped(graphics, "2. Scanne le QR code avec l'appareil photo.", y, WHITE, textWidth) + 4;
		y = wrapped(graphics, "3. Si la page ne s'ouvre pas : autorise Java dans le pare-feu de Windows.", y, WHITE, textWidth) + 8;
		y = wrapped(graphics, "Adresse :", y, GRAY, textWidth);
		wrapped(graphics, url, y, AQUA, textWidth);
		graphics.text(font, "● Serveur ouvert sur le Wi-Fi", panelLeft + 78, height - 18, GREEN, true);
	}

	private int wrapped(GuiGraphicsExtractor graphics, String text, int y, int color) {
		return wrapped(graphics, text, y, color, panelWidth);
	}

	/** Texte sur plusieurs lignes ; renvoie la position sous le texte. */
	private int wrapped(GuiGraphicsExtractor graphics, String text, int y, int color, int maxWidth) {
		// textWithWordWrap renvoie déjà la position y sous la dernière ligne
		return graphics.textWithWordWrap(font, Component.literal(text), panelLeft, y, maxWidth, color);
	}
}
