package servidor;

import java.util.List;

import comun.Mensaje;
import comun.Protocolo;

/**
 * Configuración de una sala. Es lo que llega en CREARSALA/EDITARSALA y lo que se envía en CONFIG|nombre|max|lobos|brujas|videntes.
 */
public final class ConfigSala {

	public static final int MAX_LONGITUD_NOMBRE = 30;

	private final String nombre;
	private final int max;
	private final int lobos;
	private final int brujas;
	private final int videntes;

	private ConfigSala(String nombre, int max, int lobos, int brujas, int videntes) {
		this.nombre = nombre;
		this.max = max;
		this.lobos = lobos;
		this.brujas = brujas;
		this.videntes = videntes;
	}

	/** Recibe nombre|max|lobos|brujas|videntes y devuelve null si falta algo o si no es válida */
	public static ConfigSala parsear(List<String> args) {
		if (args.size() != 5) {
			return null;
		}
		String nombre = Protocolo.limpiarTexto(args.get(0));
		if (nombre.length() > MAX_LONGITUD_NOMBRE) {
			nombre = nombre.substring(0, MAX_LONGITUD_NOMBRE).trim();
		}
		if (nombre.isEmpty()) {
			return null;
		}
		try {
			ConfigSala c = new ConfigSala(nombre,
					Integer.parseInt(args.get(1).trim()),
					Integer.parseInt(args.get(2).trim()),
					Integer.parseInt(args.get(3).trim()),
					Integer.parseInt(args.get(4).trim()));
			return c.esValida() ? c : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private boolean esValida() {
		return max >= Protocolo.MIN_JUGADORES && max <= Protocolo.MAX_JUGADORES
				&& lobos >= 1 && brujas >= 0 && videntes >= 0
				&& lobos + brujas + videntes <= max
				&& lobos < max - lobos;
	}

	public Mensaje toMensaje() {
		return new Mensaje(Protocolo.CONFIG,
				List.of(nombre, String.valueOf(max), String.valueOf(lobos), String.valueOf(brujas), String.valueOf(videntes)));
	}

	public String getNombre() { return nombre; }
	public int getMax() { return max; }
	public int getLobos() { return lobos; }
	public int getBrujas() { return brujas; }
	public int getVidentes() { return videntes; }
}
