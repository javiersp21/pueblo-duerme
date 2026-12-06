package servidor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import comun.Mensaje;
import comun.Protocolo;

/**
 * Se guarda la configuración de la sala, quienes están y su anfitrión.
 * Todos los métodos públicos son synchronized, porque los llaman los hilos de
 * todos los clientes. Una sala nunca llama al GestorSalas
 *
 * La sala se crea "sin anfitrión" y no es visible
 * ni se puede entrar hasta que el creador hace UNIRSE
 * Si el anfitrión se va, pasa al siguiente jugador
 */
public class Sala {

	private final String id;
	private final ConexionCliente creador;
	private ConfigSala config;

	private final Map<String, ConexionCliente> jugadores = new LinkedHashMap<>();
	private ConexionCliente anfitrion = null;
	private boolean partidaEnCurso = false;   // TODO lo activará la partida
	private boolean cerrada = false;

	public Sala(String id, ConexionCliente creador, ConfigSala config) {
		this.id = id;
		this.creador = creador;
		this.config = config;
	}

	public String getId() {
		return id;
	}

	/** Visible = ya tiene anfitrión y no está cerrada. */
	public synchronized boolean esVisible() {
		return !cerrada && anfitrion != null;
	}

	/**Devuelve una lista con id, nombre, numJugadores, max y estado */
	public synchronized List<String> resumen() {
		return List.of(id, config.getNombre(), String.valueOf(jugadores.size()), String.valueOf(config.getMax()),
				partidaEnCurso ? Protocolo.ESTADO_EN_CURSO : Protocolo.ESTADO_ESPERANDO);
	}

	/** Se intenta unir al cliente, devuelve true si ha entrado. */
	public synchronized boolean unir(ConexionCliente c, String nick) {
		if (cerrada || (anfitrion == null && c != creador)) {
			c.enviarError(Protocolo.ERR_SALA_NO_EXISTE);   // aún no está lista o ya se cerró
			return false;
		}
		if (c.getNick() != null) {
			c.enviarError(Protocolo.ERR_NO_PERMITIDO);
			return false;
		}
		if (partidaEnCurso) {
			c.enviarError(Protocolo.ERR_PARTIDA_EN_CURSO);
			return false;
		}
		if (jugadores.size() >= config.getMax()) {
			c.enviarError(Protocolo.ERR_SALA_LLENA);
			return false;
		}
		if (!Protocolo.nickValido(nick)) {
			c.enviarError(Protocolo.ERR_NICK_INVALIDO);
			return false;
		}
		if (jugadores.containsKey(nick.toLowerCase())) {
			c.enviarError(Protocolo.ERR_NICK_EN_USO);
			return false;
		}

		c.setNick(nick);
		jugadores.put(nick.toLowerCase(), c);
		boolean esAnfitrion = (anfitrion == null);
		if (esAnfitrion) {
			anfitrion = c;
		}

		c.enviar(new Mensaje(Protocolo.BIENVENIDA, List.of(nick, esAnfitrion ? "1" : "0")));
		c.enviar(new Mensaje(Protocolo.SALA, nicks()));          // incluye al propio jugador
		c.enviar(config.toMensaje());
		difundir(new Mensaje(Protocolo.ENTRO, nick), c);         // el resto se entera de que ha entrado
		System.out.println("[Sala " + id + "] Entra " + nick + " (" + jugadores.size() + " jugadores)");
		return true;
	}

	/** Saca al cliente de la sala si estaba, se puede llamar varias veces. */
	public synchronized void quitar(ConexionCliente c) {
		String nick = c.getNick();
		if (nick == null || jugadores.remove(nick.toLowerCase()) == null) {
			return;
		}
		difundir(new Mensaje(Protocolo.SALIO, nick), c);
		System.out.println("[Sala " + id + "] Sale " + nick + " (" + jugadores.size() + " jugadores)");

		if (c == anfitrion) {
			anfitrion = jugadores.isEmpty() ? null : jugadores.values().iterator().next();
			if (anfitrion != null) {
				// Todos se enteran de quién es el nuevo anfitrión
				difundir(new Mensaje(Protocolo.ANFITRION, anfitrion.getNick()), null);
			}
		}
	}

	/** EDITARSALA|nombre|max|lobos|brujas|videntes. 
	 * Solo lo usa el anfitrión y solo antes de empezar. 
	 **/
	public synchronized void editar(ConexionCliente c, List<String> args) {
		if (c != anfitrion) {
			c.enviarError(Protocolo.ERR_NO_ANFITRION);
			return;
		}
		if (partidaEnCurso) {
			c.enviarError(Protocolo.ERR_PARTIDA_EN_CURSO);
			return;
		}
		ConfigSala nueva = ConfigSala.parsear(args);
		if (nueva == null || nueva.getMax() < jugadores.size()) {
			c.enviarError(Protocolo.ERR_CONFIG_INVALIDA);
			return;
		}
		config = nueva;
		difundir(config.toMensaje(), null);
	}

	/** Si no queda nadie, la marca como cerrada (nadie podrá entrar) y devuelve true. */
	public synchronized boolean cerrarSiVacia() {
		if (jugadores.isEmpty()) {
			cerrada = true;
		}
		return cerrada;
	}

	private List<String> nicks() {
		List<String> lista = new ArrayList<>();
		for (ConexionCliente c : jugadores.values()) {
			lista.add(c.getNick());
		}
		return lista;
	}

	/** Envía un mensaje a todos menos a "excepto" (puede ser null) */
	private void difundir(Mensaje m, ConexionCliente excepto) {
		for (ConexionCliente c : jugadores.values()) {
			if (c != excepto) {
				c.enviar(m);
			}
		}
	}
}
