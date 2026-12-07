package servidor;

import java.util.List;

import comun.Mensaje;
import comun.Protocolo;

/**
 * Configuración de una sala. Es lo que llega en CREARSALA/EDITARSALA y lo que se envía en CONFIG|nombre|max|lobos|brujas|videntes|revelarRol|votoPublico|segNoche|segDebate|segVotacion
 *(los cinco últimos son opcionales, si no se ponen se toman los por defecto) 
 */
public final class ConfigSala {

	public static final int MAX_LONGITUD_NOMBRE = 30;
	public static final int MIN_SEGUNDOS_FASE = 5;
	public static final int MAX_SEGUNDOS_FASE = 300;

	// Valores por defecto
	static final boolean DEFECTO_REVELAR_ROL = true;
	static final boolean DEFECTO_VOTO_PUBLICO = false;
	static final int DEFECTO_NOCHE_SEG = 30;
	static final int DEFECTO_DEBATE_SEG = 60;
	static final int DEFECTO_VOTACION_SEG = 20;

	private final String nombre;
	private final int max;
	private final int lobos;
	private final int brujas;
	private final int videntes;
	private final boolean revelarRol;
	private final boolean votoPublico;
	private final int segNoche;
	private final int segDebate;
	private final int segVotacion;

	private ConfigSala(String nombre, int max, int lobos, int brujas, int videntes,
			boolean revelarRol, boolean votoPublico, int segNoche, int segDebate, int segVotacion) {
		this.nombre = nombre;
		this.max = max;
		this.lobos = lobos;
		this.brujas = brujas;
		this.videntes = videntes;
		this.revelarRol = revelarRol;
		this.votoPublico = votoPublico;
		this.segNoche = segNoche;
		this.segDebate = segDebate;
		this.segVotacion = segVotacion;
	}

	/** Recibe los argumentos de CREARSALA/EDITARSALA (de 5 a 10) y devuelve null si falta algo o si no es válida */
	public static ConfigSala parsear(List<String> args) {
		if (args.size() < 5 || args.size() > 10) {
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
			int max = Integer.parseInt(args.get(1).trim());
			int lobos = Integer.parseInt(args.get(2).trim());
			int brujas = Integer.parseInt(args.get(3).trim());
			int videntes = Integer.parseInt(args.get(4).trim());
			boolean revelarRol = tieneValor(args, 5) ? parsearBooleano(args.get(5)) : DEFECTO_REVELAR_ROL;
			boolean votoPublico = tieneValor(args, 6) ? parsearBooleano(args.get(6)) : DEFECTO_VOTO_PUBLICO;
			int segNoche = tieneValor(args, 7) ? parsearDuracion(args.get(7)) : DEFECTO_NOCHE_SEG;
			int segDebate = tieneValor(args, 8) ? parsearDuracion(args.get(8)) : DEFECTO_DEBATE_SEG;
			int segVotacion = tieneValor(args, 9) ? parsearDuracion(args.get(9)) : DEFECTO_VOTACION_SEG;
			ConfigSala c = new ConfigSala(nombre, max, lobos, brujas, videntes, revelarRol, votoPublico,
					segNoche, segDebate, segVotacion);
			return c.rolesValidos() ? c : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static boolean tieneValor(List<String> args, int i) {
		return args.size() > i && !args.get(i).trim().isEmpty();
	}

	private static boolean parsearBooleano(String texto) {
		switch (texto.trim()) {
		case "1":
			return true;
		case "0":
			return false;
		default:
			throw new NumberFormatException("Se esperaba 0 o 1: " + texto);
		}
	}

	/** Segundos de una fase, solo si vienen indicados */
	private static int parsearDuracion(String texto) {
		int segundos = Integer.parseInt(texto.trim());
		if (segundos < MIN_SEGUNDOS_FASE || segundos > MAX_SEGUNDOS_FASE) {
			throw new NumberFormatException("Duración fuera de rango: " + segundos);
		}
		return segundos;
	}

	private boolean rolesValidos() {
		return max >= Protocolo.MIN_JUGADORES && max <= Protocolo.MAX_JUGADORES && lobos >= 1 && brujas >= 0
			   && videntes >= 0 && lobos + brujas + videntes <= max && lobos < max - lobos;
	}

	public int minimoParaEmpezar() {
		return Math.max(Protocolo.MIN_JUGADORES, Math.max(lobos + brujas + videntes, 2 * lobos + 1));
	}

	/** CONFIG|nombre|max|lobos|brujas|videntes|revelarRol|votoPublico|segNoche|segDebate|segVotacion */
	public Mensaje toMensaje() {
		return new Mensaje(Protocolo.CONFIG, List.of(nombre, String.valueOf(max), String.valueOf(lobos),
				String.valueOf(brujas), String.valueOf(videntes), revelarRol ? "1" : "0", votoPublico ? "1" : "0",
				String.valueOf(segNoche), String.valueOf(segDebate), String.valueOf(segVotacion)));
	}

	public String getNombre() { return nombre; }
	public int getMax() { return max; }
	public int getLobos() { return lobos; }
	public int getBrujas() { return brujas; }
	public int getVidentes() { return videntes; }
	public boolean isRevelarRol() { return revelarRol; }
	public boolean isVotoPublico() { return votoPublico; }
	public int getSegNoche() { return segNoche; }
	public int getSegDebate() { return segDebate; }
	public int getSegVotacion() { return segVotacion; }
}
