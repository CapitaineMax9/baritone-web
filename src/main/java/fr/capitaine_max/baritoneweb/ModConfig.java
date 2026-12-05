package fr.capitaine_max.baritoneweb;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Réglages du mod gardés d'un lancement à l'autre, dans {@code config/baritoneweb.json} :
 * {"garderCode": true, "code": "..."}. Le code n'y est écrit que si « Garder le même code » est activé.
 * Sans dépendance au jeu : testable.
 */
public final class ModConfig {
	private final Path file;
	private boolean keepToken;
	private String token;

	public ModConfig(Path file) {
		this.file = file;
	}

	public boolean keepToken() {
		return keepToken;
	}

	/** Code gardé, ou {@code null} (option désactivée, ou code absent ou invalide). */
	public String token() {
		return keepToken && AccessToken.isValid(token) ? token : null;
	}

	/** Lit le fichier ; un fichier absent ou abîmé donne les valeurs par défaut (code non gardé). */
	public ModConfig load() {
		keepToken = false;
		token = null;
		try {
			if (!Files.exists(file)) {
				return this;
			}
			JsonElement root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
			if (root.isJsonObject()) {
				JsonObject json = root.getAsJsonObject();
				keepToken = json.has("garderCode") && json.get("garderCode").isJsonPrimitive()
						&& json.get("garderCode").getAsBoolean();
				token = json.has("code") && json.get("code").isJsonPrimitive() ? json.get("code").getAsString() : null;
			}
		} catch (IOException | RuntimeException e) {
			BaritoneWebMod.LOGGER.warn("Baritone Web : {} illisible, réglages par défaut", file, e);
			keepToken = false;
			token = null;
		}
		return this;
	}

	/**
	 * Active ou coupe « Garder le même code » et enregistre le fichier.
	 * Coupé : le code est effacé du fichier (un nouveau code sera créé au prochain lancement).
	 */
	public void setKeepToken(boolean keep, String currentToken) throws IOException {
		keepToken = keep;
		token = keep ? currentToken : null;
		save();
	}

	/** Nouveau code : enregistré seulement si l'option est active. */
	public void tokenChanged(String newToken) throws IOException {
		if (keepToken) {
			token = newToken;
			save();
		}
	}

	private void save() throws IOException {
		JsonObject json = new JsonObject();
		json.addProperty("garderCode", keepToken);
		if (keepToken && token != null) {
			json.addProperty("code", token);
		}
		Files.createDirectories(file.toAbsolutePath().getParent());
		// Écriture dans un fichier temporaire puis remplacement : jamais de fichier à moitié écrit
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");
		Files.writeString(temp, json.toString(), StandardCharsets.UTF_8);
		Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
	}
}
