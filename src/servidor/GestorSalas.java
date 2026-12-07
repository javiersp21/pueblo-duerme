package servidor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import comun.Mensaje;
import comun.Protocolo;

/**
 * Conoce todas las salas del servidor: crea, busca, devuelve la lista y borra las que se quedan vacías.
 *
 * Orden de bloqueos: primero el gestor y luego la sala. Sala no llama nunca al gestor, solo ConexionCliente ya fuera de la sala
 */
public class GestorSalas {

	private final Map<String, Sala> salas = new LinkedHashMap<>();
	private int siguienteId = 1;

	public synchronized Sala crear(ConexionCliente creador, ConfigSala config) {
		String id = String.valueOf(siguienteId++);
		Sala sala = new Sala(id, creador, config);
		salas.put(id, sala);
		System.out.println("[Gestor] Sala " + id + " creada: " + config.getNombre());
		return sala;
	}

	public synchronized Sala buscar(String id) {
		return id == null ? null : salas.get(id.trim());
	}

	/** SALAS|id|nombre|numJugadores|max|estado|... (solo salas visibles) */
	public synchronized Mensaje listado() {
		List<String> args = new ArrayList<>();
		for (Sala s : salas.values()) {
			if (s.esVisible()) {
				args.addAll(s.resumen());
			}
		}
		return new Mensaje(Protocolo.SALAS, args);
	}

	public synchronized int numSalas() {
		return salas.size();
	}

	/** Borra la sala si no queda nadie y la deja cerrada */
	public synchronized void eliminarSiVacia(Sala sala) {
		if (sala.cerrarSiVacia() && salas.remove(sala.getId()) != null) {
			System.out.println("[Gestor] Sala " + sala.getId() + " eliminada");
		}
	}
}
