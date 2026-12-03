package fr.capitaine_max.baritoneweb;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Point d'entrée du mod (côté client uniquement).
 * Démarrera plus tard le serveur web et enregistrera la touche B.
 */
public class BaritoneWebMod implements ClientModInitializer {
	public static final String MOD_ID = "baritoneweb";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		LOGGER.info("Baritone Web chargé.");
	}
}
