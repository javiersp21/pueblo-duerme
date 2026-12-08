package servidor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import comun.Mensaje;
import comun.Protocolo;

/**
 * Una partida en marcha. Tiene un hilo propio que recorre el bucle del guion:
 * noche -> amanecer (eventos de la noche) -> debate -> votación -> (comprobar victoria) -> noche...
 *
 * Concurrencia: los hilos de los clientes NUNCA tocan el estado de la partida,
 * solo meten eventos en una cola sincronizada (encolar / desconexion / abortar). Todo el
 * estado lo lee y modifica únicamente el hilo de la partida, así que los mapas y listas
 * de juego no necesitan synchronized.
 */
public class Partida implements Runnable {

	private enum Tipo { ACCION, DESCONEXION, ABORTAR }

	private static final class Evento {
		final Tipo tipo;
		final ConexionCliente origen;
		final Mensaje mensaje;

		Evento(Tipo tipo, ConexionCliente origen, Mensaje mensaje) {
			this.tipo = tipo;
			this.origen = origen;
			this.mensaje = mensaje;
		}
	}

	private final Sala sala;
	private final ConfigSala config;
	private final Random azar = new Random();
	private final List<Jugador> jugadores = new ArrayList<>();
	private final Map<ConexionCliente, Jugador> porConexion = new HashMap<>();
	private final LinkedList<Evento> cola = new LinkedList<>();

	private volatile boolean abortada = false;
	private String fase = "";
	private String ganador = null;

	// Estado de la noche en curso
	private final Map<Jugador, Jugador> votosLobos = new HashMap<>();   // lobo -> víctima que propone
	private final Set<Jugador> yaActuaron = new HashSet<>();            // una sola acción por noche
	private final List<Jugador> matadosPorBruja = new ArrayList<>();
	private final Set<Jugador> salvados = new HashSet<>();
	private final Map<Jugador, Jugador> votos = new HashMap<>();        // votante -> elegido (null = pasar)

	public Partida(Sala sala, List<ConexionCliente> conexiones, ConfigSala config) {
		this.sala = sala;
		this.config = config;
		List<Rol> roles = repartir(conexiones.size(), config, azar);
		for (int i = 0; i < conexiones.size(); i++) {
			Jugador j = new Jugador(conexiones.get(i), roles.get(i));
			jugadores.add(j);
			porConexion.put(conexiones.get(i), j);
		}
	}

	static List<Rol> repartir(int numJugadores, ConfigSala config, Random azar) {
		List<Rol> roles = new ArrayList<>();
		anadir(roles, Rol.LOBO, config.getLobos());
		anadir(roles, Rol.BRUJA, config.getBrujas());
		anadir(roles, Rol.VIDENTE, config.getVidentes());
		anadir(roles, Rol.ALDEANO, numJugadores - roles.size());
		Collections.shuffle(roles, azar);
		return roles;
	}

	private static void anadir(List<Rol> roles, Rol rol, int veces) {
		for (int i = 0; i < veces; i++) {
			roles.add(rol);
		}
	}


	public void comenzar() {
		new Thread(this, "partida").start();
	}

	/** Una acción de un cliente: CHAT, MATAR, VER, SALVAR, VOTAR, PASAR. */
	public void encolar(ConexionCliente origen, Mensaje m) {
		encolarEvento(new Evento(Tipo.ACCION, origen, m));
	}

	public void desconexion(ConexionCliente origen) {
		Jugador j = porConexion.get(origen);   // el mapa no cambia tras el constructor
		if (j != null) {
			j.abandonar();   // ya no recibe nada de esta partida
		}
		encolarEvento(new Evento(Tipo.DESCONEXION, origen, null));
	}

	/** Termina la partida sin ganador (ej: si la sala se queda vacía). */
	public void abortar() {
		abortada = true;
		encolarEvento(new Evento(Tipo.ABORTAR, null, null));
	}

	private void encolarEvento(Evento e) {
		synchronized (cola) {
			cola.add(e);
			cola.notifyAll();
		}
	}


// ------------- Bucle de la partida (hilo aparte) ------------------

	@Override
	public void run() {
		try {
			iniciar();
			while (seguir()) {
				noche();
				if (seguir()) amanecer();
				if (seguir()) debate();
				if (seguir()) votacion();
			}
			if (ganador != null) {
				anunciarFin();
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (RuntimeException e) {
			e.printStackTrace();   // un fallo aquí no deja la sala bloqueada
		} finally {
			sala.partidaTerminada(this);
		}
	}

	private boolean seguir() {
		return ganador == null && !abortada;
	}

	/** Desvela a cada jugador su rol (los lobos ven también a sus compañeros) y anuncia quién está vivo. */
	private void iniciar() {
		for (Jugador j : jugadores) {
			List<String> args = new ArrayList<>();
			args.add(j.getRol().getCodigo());
			if (j.getRol().esLobo()) {
				for (Jugador otro : jugadores) {
					if (otro != j && otro.getRol().esLobo()) {
						args.add(otro.getNick());
					}
				}
			}
			j.enviar(new Mensaje(Protocolo.ROL, args));
		}
		difundir(new Mensaje(Protocolo.VIVOS, nicksVivos()));
	}

	// ---- Noche ----

	private void noche() throws InterruptedException {
		votosLobos.clear();
		yaActuaron.clear();
		matadosPorBruja.clear();
		salvados.clear();
		cambiarFase(Protocolo.FASE_NOCHE, config.getSegNoche());
		// Siempre dura lo mismo aunque todos hayan actuado
		esperar(config.getSegNoche(), false);
	}

	/** Se anuncia lo ocurrido durante la noche. */
	private void amanecer() {
		List<Jugador> muertos = new ArrayList<>();
		Jugador victima = elegirVictimaLobos();
		if (victima != null && !salvados.contains(victima)) {
			muertos.add(victima);
		}
		for (Jugador j : matadosPorBruja) {
			if (j.estaVivo() && !muertos.contains(j)) {
				muertos.add(j);
			}
		}
		if (muertos.isEmpty()) {
			difundir(new Mensaje(Protocolo.SIN_MUERTE, Protocolo.CAUSA_NOCHE));
		} else {
			for (Jugador j : muertos) {
				morir(j, Protocolo.CAUSA_NOCHE);
			}
		}
		comprobarVictoria();
	}

	/** La víctima con más votos de los lobos vivos. si hay empate al azar entre los empatados. null si nadie votó. */
	private Jugador elegirVictimaLobos() {
		Map<Jugador, Integer> cuentas = new HashMap<>();
		for (Jugador lobo : votosLobos.keySet()) {
			Jugador victima = votosLobos.get(lobo);
			if (lobo.estaVivo() && victima.estaVivo()) {
				sumarVoto(cuentas, victima);
			}
		}
		int max = 0;
		for (int v : cuentas.values()) {
			max = Math.max(max, v);
		}
		List<Jugador> empatados = new ArrayList<>();
		for (Jugador j : jugadores) {   // se recorre 'jugadores' (orden fijo) para que el sorteo no dependa del HashMap
			if (cuentas.getOrDefault(j, 0) == max && max > 0) {
				empatados.add(j);
			}
		}
		return empatados.isEmpty() ? null : empatados.get(azar.nextInt(empatados.size()));
	}

	// ---- Día ----

	private void debate() throws InterruptedException {
		cambiarFase(Protocolo.FASE_DEBATE, config.getSegDebate());
		esperar(config.getSegDebate(), false);
	}

	private void votacion() throws InterruptedException {
		votos.clear();
		cambiarFase(Protocolo.FASE_VOTACION, config.getSegVotacion());
		esperar(config.getSegVotacion(), true);   // aquí sí se puede terminar antes: no revela nada
		if (seguir()) {
			resolverVotacion();
		}
	}

	private boolean todosHanVotado() {
		for (Jugador j : jugadores) {
			if (j.estaVivo() && !votos.containsKey(j)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Gana la opción con más votos. "Pasar" cuenta como una opción más: si pasar gana o empata
	 * con alguien, o hay empate entre jugadores, o nadie votó, no muere nadie.
	 */
	private void resolverVotacion() {
		Map<Jugador, Integer> cuentas = new HashMap<>();
		int pasar = 0;
		for (Jugador votante : votos.keySet()) {
			if (!votante.estaVivo()) {
				continue;
			}
			Jugador elegido = votos.get(votante);
			if (elegido == null) {
				pasar++;
			} else if (elegido.estaVivo()) {
				sumarVoto(cuentas, elegido);
			}
		}
		int max = pasar;
		for (int v : cuentas.values()) {
			max = Math.max(max, v);
		}
		List<Jugador> primeros = new ArrayList<>();
		for (Jugador j : jugadores) {
			if (max > 0 && cuentas.getOrDefault(j, 0) == max) {
				primeros.add(j);
			}
		}
		boolean pasarEmpata = (pasar == max);
		if (max > 0 && !pasarEmpata && primeros.size() == 1) {
			morir(primeros.get(0), Protocolo.CAUSA_VOTO);
		} else {
			difundir(new Mensaje(Protocolo.SIN_MUERTE, Protocolo.CAUSA_VOTO));
		}
		comprobarVictoria();
	}

	// ---- Fin ----

	/** Guion fase 4. Se llama tras cada muerte. */
	private void comprobarVictoria() {
		int lobos = 0;
		int resto = 0;
		for (Jugador j : jugadores) {
			if (j.estaVivo()) {
				if (j.getRol().esLobo()) {
					lobos++;
				} else {
					resto++;
				}
			}
		}
		if (lobos == 0) {
			ganador = Protocolo.GANA_PUEBLO;
		} else if (lobos >= resto) {
			ganador = Protocolo.GANAN_LOBOS;
		}
	}

	/** FIN|ganador|nick=ROL|nick=ROL... */
	private void anunciarFin() {
		List<String> args = new ArrayList<>();
		args.add(ganador);
		for (Jugador j : jugadores) {
			args.add(j.getNick() + "=" + j.getRol().getCodigo());
		}
		difundir(new Mensaje(Protocolo.FIN, args));
	}

// --------------------------------

	private void cambiarFase(String nueva, int segundos) {
		fase = nueva;
		difundir(new Mensaje(Protocolo.FASE, List.of(nueva, String.valueOf(segundos))));
	}

	/** Espera 'segundos' procesando los eventos que lleguen. Sale antes si la partida acaba/aborta o todos votaron (si esperarVotos). */
	private void esperar(int segundos, boolean esperarVotos) throws InterruptedException {
		long fin = System.currentTimeMillis() + segundos * 1000L;
		while (seguir() && !(esperarVotos && todosHanVotado())) {
			long restoMs = fin - System.currentTimeMillis();
			if (restoMs <= 0) {
				return;
			}
			Evento e;
			synchronized (cola) {
				while (cola.isEmpty() && seguir() && !(esperarVotos && todosHanVotado())) {
					restoMs = fin - System.currentTimeMillis();
					if (restoMs <= 0) {
						return;
					}
					cola.wait(restoMs);
				}
				if (!seguir() || (esperarVotos && todosHanVotado())) {
					return;
				}
				e = cola.removeFirst();
			}
			procesar(e);
		}
	}

	private void procesar(Evento e) {
		switch (e.tipo) {
		case ABORTAR:
			break;   // abortada ya está activada; 'seguir()' lo detecta
		case DESCONEXION:
			Jugador j = porConexion.get(e.origen);
			if (j != null && j.estaVivo()) {
				morir(j, Protocolo.CAUSA_DESCONEXION);
				comprobarVictoria();
			}
			break;
		case ACCION:
			accion(e.origen, e.mensaje);
			break;
		}
	}

	//---- Acciones de jugadores ------

	private void accion(ConexionCliente origen, Mensaje m) {
		Jugador j = porConexion.get(origen);
		if (j == null) {
			return;
		}
		switch (m.getComando()) {
		case Protocolo.CHAT:
			chat(j, m.getArg(0));
			break;
		case Protocolo.MATAR:
			matar(j, m.getArg(0));
			break;
		case Protocolo.VER:
			ver(j, m.getArg(0));
			break;
		case Protocolo.SALVAR:
			salvar(j, m.getArg(0));
			break;
		case Protocolo.VOTAR:
			votar(j, m.getArg(0), false);
			break;
		case Protocolo.PASAR:
			votar(j, null, true);
			break;
		default:
			j.enviarError(Protocolo.ERR_COMANDO_DESCONOCIDO);
		}
	}

	/**
	 * De noche solo hablan los lobos (canal LOBOS); de día, los vivos con todos (canal TODOS).
	 * Los muertos hablan solo entre ellos (canal MUERTOS), en cualquier fase, y siguen viendo el chat de los vivos.
	 */
	private void chat(Jugador j, String texto) {
		String limpio = Protocolo.limpiarTexto(texto);
		if (limpio.isEmpty()) {
			return;
		}
		if (!j.estaVivo()) {
			Mensaje m = new Mensaje(Protocolo.CHAT, List.of(Protocolo.CANAL_MUERTOS, j.getNick(), limpio));
			for (Jugador otro : jugadores) {
				if (!otro.estaVivo()) {
					otro.enviar(m);
				}
			}
			return;
		}
		if (Protocolo.FASE_NOCHE.equals(fase)) {
			if (!j.getRol().esLobo()) {
				j.enviarError(Protocolo.ERR_NO_PERMITIDO);
				return;
			}
			Mensaje m = new Mensaje(Protocolo.CHAT, List.of(Protocolo.CANAL_LOBOS, j.getNick(), limpio));
			for (Jugador otro : jugadores) {
				if (otro.getRol().esLobo()) {
					otro.enviar(m);
				}
			}
		} else {
			difundir(new Mensaje(Protocolo.CHAT, List.of(Protocolo.CANAL_TODOS, j.getNick(), limpio)));
		}
	}

	/** MATAR|nick: los lobos proponen víctima (se decide por mayoría); la bruja mata directamente, una vez por partida. */
	private void matar(Jugador j, String objetivo) {
		if (!comprobarAccionNocturna(j, Protocolo.ROLESREQ_MATAR)) {
			return;
		}
		Jugador t = buscarVivo(objetivo);
		if (t == null || t == j || (j.getRol().esLobo() && t.getRol().esLobo())) {
			j.enviarError(Protocolo.ERR_JUGADOR_NO_VALIDO);
			return;
		}
		if (j.getRol().esLobo()) {
			votosLobos.put(j, t);
		} else {
			if (j.haUsadoMatar()) {
				j.enviarError(Protocolo.ERR_NO_PERMITIDO);
				return;
			}
			j.usarMatar();
			matadosPorBruja.add(t);
			j.enviar(new Mensaje(Protocolo.BRUJA_MATADO));
		}
		yaActuaron.add(j);
	}

	/** VER|nick: el vidente descubre el rol de otro jugador vivo. */
	private void ver(Jugador j, String objetivo) {
		if (!comprobarAccionNocturna(j, Protocolo.ROLESREQ_VER)) {
			return;
		}
		Jugador t = buscarVivo(objetivo);
		if (t == null || t == j) {
			j.enviarError(Protocolo.ERR_JUGADOR_NO_VALIDO);
			return;
		}
		j.enviar(new Mensaje(Protocolo.VISION, List.of(t.getNick(), t.getRol().getCodigo())));
		yaActuaron.add(j);
	}

	/**
	 * SALVAR|nick: la bruja protege a un jugador vivo (ella misma incluida) del ataque de los lobos.
	 * No sabe si había sido la víctima. Una vez por partida. No protege de la poción de otra bruja.
	 */
	private void salvar(Jugador j, String objetivo) {
		if (!comprobarAccionNocturna(j, Protocolo.ROLESREQ_SALVAR)) {
			return;
		}
		Jugador t = buscarVivo(objetivo);
		if (t == null) {
			j.enviarError(Protocolo.ERR_JUGADOR_NO_VALIDO);
			return;
		}
		if (j.haUsadoSalvar()) {
			j.enviarError(Protocolo.ERR_NO_PERMITIDO);
			return;
		}
		j.usarSalvar();
		salvados.add(t);
		j.enviar(new Mensaje(Protocolo.BRUJA_SALVADO));
		yaActuaron.add(j);
	}

	/** Comprobaciones comunes de MATAR/VER/SALVAR: de noche, vivo, con el rol adecuado y sin haber actuado ya. */
	private boolean comprobarAccionNocturna(Jugador j, List<String> rolesPermitidos) {
		if (!Protocolo.FASE_NOCHE.equals(fase)) {
			j.enviarError(Protocolo.ERR_FUERA_DE_FASE);
			return false;
		}
		if (!j.estaVivo() || !rolesPermitidos.contains(j.getRol().getCodigo()) || yaActuaron.contains(j)) {
			j.enviarError(Protocolo.ERR_NO_PERMITIDO);
			return false;
		}
		return true;
	}

	/** VOTAR|nick o PASAR (voto "no matar a nadie"). Uno por jugador y votación. Es secreto salvo que la sala tenga votoPublico. */
	private void votar(Jugador j, String objetivo, boolean pasar) {
		if (!Protocolo.FASE_VOTACION.equals(fase)) {
			j.enviarError(Protocolo.ERR_FUERA_DE_FASE);
			return;
		}
		if (!j.estaVivo() || votos.containsKey(j)) {
			j.enviarError(Protocolo.ERR_NO_PERMITIDO);
			return;
		}
		Jugador elegido = null;
		if (!pasar) {
			elegido = buscarVivo(objetivo);
			if (elegido == null || elegido == j) {
				j.enviarError(Protocolo.ERR_JUGADOR_NO_VALIDO);
				return;
			}
		}
		votos.put(j, elegido);
		if (config.isVotoPublico()) {
			difundir(new Mensaje(Protocolo.VOTO, List.of(j.getNick(), elegido == null ? "" : elegido.getNick())));
		}
	}

	//------------- Otros ---------------

	/** MUERTO|nick|causa|rol (el rol solo si la sala tiene activado revelarRol). */
	private void morir(Jugador j, String causa) {
		j.matar();
		List<String> args = new ArrayList<>();
		args.add(j.getNick());
		args.add(causa);
		if (config.isRevelarRol()) {
			args.add(j.getRol().getCodigo());
		}
		difundir(new Mensaje(Protocolo.MUERTO, args));
	}

	private static void sumarVoto(Map<Jugador, Integer> cuentas, Jugador objetivo) {
		Integer actual = cuentas.get(objetivo);
		cuentas.put(objetivo, actual == null ? 1 : actual + 1);
	}

	private Jugador buscarVivo(String nick) {
		for (Jugador j : jugadores) {
			if (j.estaVivo() && j.getNick().equalsIgnoreCase(nick)) {
				return j;
			}
		}
		return null;
	}

	private List<String> nicksVivos() {
		List<String> nicks = new ArrayList<>();
		for (Jugador j : jugadores) {
			if (j.estaVivo()) {
				nicks.add(j.getNick());
			}
		}
		return nicks;
	}

	/** A todos los jugadores de la partida (vivos, muertos y los que se hayan ido, que simplemente no recibirán nada). */
	private void difundir(Mensaje m) {
		for (Jugador j : jugadores) {
			j.enviar(m);
		}
	}
}