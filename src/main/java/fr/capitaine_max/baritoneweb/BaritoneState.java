package fr.capitaine_max.baritoneweb;

/**
 * État de Baritone, lu par {@link BaritoneBridge#readState()}.
 * Sans dépendance à Baritone ni à Minecraft (testable).
 *
 * @param active  Baritone travaille (trajet ou processus en cours)
 * @param process nom du processus en cours (ex. « Mine diamond_ore »), ou {@code null}
 * @param goal    objectif lisible (ex. « GoalBlock{x=10,y=64,z=-20} »), ou {@code null}
 */
public record BaritoneState(boolean active, String process, String goal) {
	public static final BaritoneState IDLE = new BaritoneState(false, null, null);
}
