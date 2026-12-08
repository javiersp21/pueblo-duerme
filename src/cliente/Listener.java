package cliente;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import comun.Mensaje;
import comun.Protocolo;

public class Listener {

	private final IClienteUI ui;
	private final Object lock = new Object();
	private ClienteConexion conexion;
	private volatile String idRecibido = null;
	private volatile String idSala = null;
	private volatile String nick = "";
	private volatile boolean anfitrion = false;
	private volatile String fase = "";
	private volatile String rol = "";
	private volatile boolean terminado = false;
	private volatile boolean conexionPerdida = false;
	private volatile boolean unido = false;
	private volatile boolean esperandoUnion = false;
	private volatile boolean errorSalaEnUnion = false;
	private volatile boolean esperandoCreacion = false;
	private volatile List<String> salasRecibidas = null;
	private volatile boolean vivo = true;
	private volatile boolean brujaMatado = false;
	private volatile boolean brujaSalvado = false;
	private volatile boolean brujaActuoNoche = false;
	private volatile boolean loboMatado = false;
	private volatile boolean votado = false;
	private volatile boolean videnteVisto = false;
	private List<String> compañeros = new ArrayList<>();
	private List<String> sala = new ArrayList<>();
	private List<String> jugadoresVivos = new ArrayList<>();

	public static void main(String[] args) {
		new Listener(new ClienteGUI()).ejecutar();
	}

	public Listener(IClienteUI ui) {
		this.ui = ui;
	}

	public void ejecutar() {
		try {
			if (!conectar()) {
				return;
			}
			while (!terminado) {
				// menu: crear sala o unirse (se vuelve aqui al salir de una sala)
				while (!unido && !terminado) {
					Boolean quiereCrear = ui.crearSala();
					if (quiereCrear == null) {
						return;
					}
					if (quiereCrear) {
						int resCrear = crearSala();
						if (resCrear < 0) {
							return;
						}
						if (resCrear == 0) {
							continue;
						}
						if (unirse(false) < 0) {
							return;
						}
					} else {
						while (!unido && !terminado) {
							List<String> salas = pedirListadoSalas();
							if (salas == null) {
								return;
							}
							ui.mostrarSalas(salas);
							String elegido = ui.pedirIdSala();
							if (elegido == null) {
								return;
							}
							if (IClienteUI.VOLVER.equals(elegido)) {
								break;
							}
							if (elegido.trim().isEmpty()) {
								continue;
							}
							idRecibido = elegido.trim();
							int res = unirse(true);
							if (res < 0) {
								return;
							}
						}
					}
				}

				// dentro de la sala
				while (!terminado && unido) {
					Accion accion = ui.leerAccion();
					if (accion == null) {
						return;
					}
					String error = procesar(accion);
					if (error != null) {
						ui.mostrarAviso(error);
					}
				}
			}
		} finally {
			cerrar();
			// si se ha perdido la conexion, desconectado() muestra el motivo y cierra
			if (!conexionPerdida) {
				ui.cerrarInterfaz();
			}
		}
	}

	private List<String> pedirListadoSalas() {
		synchronized (lock) {
			salasRecibidas = null;
		}
		conexion.enviar(new Mensaje(Protocolo.SALAS));
		synchronized (lock) {
			while (salasRecibidas == null && !terminado) {
				try {
					lock.wait();
				} catch (InterruptedException e) {
					return null;
				}
			}
			return salasRecibidas;
		}
	}

	private static final List<String> CONFIG_VOLVER = List.of(IClienteUI.VOLVER);

	private List<String> pedirConfigSala() {
		String nombre = ui.pedirNombreSala();
		if (nombre == null) {
			return null;
		}
		if (IClienteUI.VOLVER.equals(nombre)) {
			return CONFIG_VOLVER;
		}
		int maxJ = ui.pedirNumeroMaximo(Protocolo.MIN_JUGADORES, Protocolo.MAX_JUGADORES);
		if (maxJ == IClienteUI.VOLVER_NUM) {
			return CONFIG_VOLVER;
		}
		if (maxJ == Integer.MIN_VALUE) {
			return null;
		}
		int lob = ui.pedirNumeroLobos((maxJ - 1) / 2);
		if (lob == IClienteUI.VOLVER_NUM) {
			return CONFIG_VOLVER;
		}
		if (lob == Integer.MIN_VALUE) {
			return null;
		}
		int bru = ui.pedirNumeroBrujas(maxJ - lob);
		if (bru == IClienteUI.VOLVER_NUM) {
			return CONFIG_VOLVER;
		}
		if (bru == Integer.MIN_VALUE) {
			return null;
		}
		int vid = ui.pedirNumeroVidentes(maxJ - lob - bru);
		if (vid == IClienteUI.VOLVER_NUM) {
			return CONFIG_VOLVER;
		}
		if (vid == Integer.MIN_VALUE) {
			return null;
		}
		List<String> avanzadas = ui.pedirOpcionesAvanzadas();
		if (avanzadas == null) {
			return null;
		}
		if (avanzadas.size() == 1 && IClienteUI.VOLVER.equals(avanzadas.get(0))) {
			return CONFIG_VOLVER;
		}
		List<String> args = new ArrayList<>();
		args.add(nombre);
		args.add(String.valueOf(maxJ));
		args.add(String.valueOf(lob));
		args.add(String.valueOf(bru));
		args.add(String.valueOf(vid));
		args.addAll(avanzadas);
		return args;
	}

	/** @return 1 si se creo, 0 si el usuario vuelve atras, -1 si cancela/EOF. */
	public int crearSala() {
		while (!terminado) {
			List<String> args = pedirConfigSala();
			if (args == null) {
				return -1;
			}
			if (args == CONFIG_VOLVER) {
				return 0;
			}
			synchronized (lock) {
				idRecibido = null;
				esperandoCreacion = true;
			}
			conexion.enviar(new Mensaje(Protocolo.CREARSALA, args));
			synchronized (lock) {
				while (esperandoCreacion && !terminado) {
					try {
						lock.wait();
					} catch (InterruptedException e) {
						return -1;
					}
				}
				if (idRecibido != null) {
					return 1;
				}
			}
		}
		return -1;
	}

	public void cerrar() {
		synchronized (lock) {
			terminado = true;
			lock.notifyAll();
		}
		if (conexion != null) {
			conexion.enviar(new Mensaje(Protocolo.SALIR));
			conexion.cerrar(null);
		}
	}

	private boolean conectar() {
		while (true) {
			String host = ui.pedirServidor();
			if (host == null) {
				return false;
			}
			if (!host.isEmpty()) {
				ClienteConexion c = new ClienteConexion(this, host);
				try {
					c.conectar();
				} catch (IOException e) {
					ui.mostrarAviso("No se pudo conectar: " + e.getMessage());
					continue;
				}
				this.conexion = c;
				Thread hilo = new Thread(this.conexion);
				hilo.start();
				return true;
			}
		}
	}

	/**
	 * Intenta unirse a idRecibido.
	 * @return 1 si se unio, 0 si vuelve o fallo por error de sala (pedir otra sala), -1 si cancelado o desconectado.
	 */
	private int unirse(boolean puedeVolver) {
		while (!terminado) {
			synchronized (lock) {
				if (unido) {
					this.idSala = idRecibido;
					return 1;
				}
				if (errorSalaEnUnion) {
					errorSalaEnUnion = false;
					idRecibido = null;
					return 0;
				}
			}
			String nickPedido = ui.pedirNick(puedeVolver);
			if (nickPedido == null) {
				return -1;
			}
			if (puedeVolver && IClienteUI.VOLVER.equals(nickPedido)) {
				idRecibido = null;
				return 0;
			}
			if (!Protocolo.nickValido(nickPedido)) {
				ui.mostrarAviso("Nick no válido (1-16 caracteres: letras sin tilde, números y _).");
				continue;
			}
			synchronized (lock) {
				esperandoUnion = true;
				errorSalaEnUnion = false;
			}
			List<String> args = new ArrayList<>();
			args.add(idRecibido);
			args.add(nickPedido);
			conexion.enviar(new Mensaje(Protocolo.UNIRSE, args));
			synchronized (lock) {
				while (esperandoUnion && !unido && !errorSalaEnUnion && !terminado) {
					try {
						lock.wait();
					} catch (InterruptedException e) {
						return -1;
					}
				}
			}
		}
		return -1;
	}

	private String procesar(Accion a) {
		switch (a.getTipo()) {
		case EMPEZAR:
			if (!fase.isEmpty()) {
				return "La partida ya ha empezado.";
			}
			if (!anfitrion) {
				return "Solo el anfitrión puede empezar la partida.";
			}
			conexion.enviar(new Mensaje(Protocolo.EMPEZAR));
			return null;
		case EDITAR:
			if (!fase.isEmpty()) {
				return "No puedes editar la sala durante la partida.";
			}
			if (!anfitrion) {
				return "Solo el anfitrión puede editar la sala.";
			}
			List<String> args = pedirConfigSala();
			if (args != null && args != CONFIG_VOLVER) {
				conexion.enviar(new Mensaje(Protocolo.EDITARSALA, args));
			}
			return null;
		case CHAT:
			if (vivo && fase.equals(Protocolo.FASE_NOCHE) && !Protocolo.ROL_LOBO.equals(rol)) {
				return "De noche solo hablan los lobos.";
			}
			conexion.enviar(new Mensaje(Protocolo.CHAT, a.getArgumento()));
			return null;
		case VOTAR:
			return actuar(Protocolo.VOTAR, Protocolo.FASE_VOTACION, null, a.getArgumento());
		case PASAR:
			return actuar(Protocolo.PASAR, Protocolo.FASE_VOTACION, null, null);
		case MATAR:
			return actuar(Protocolo.MATAR, Protocolo.FASE_NOCHE, Protocolo.ROLESREQ_MATAR, a.getArgumento());
		case VER:
			return actuar(Protocolo.VER, Protocolo.FASE_NOCHE, Protocolo.ROLESREQ_VER, a.getArgumento());
		case SALVAR:
			return actuar(Protocolo.SALVAR, Protocolo.FASE_NOCHE, Protocolo.ROLESREQ_SALVAR, a.getArgumento());
		case SALIR_SALA:
			salirDeSala();
			return null;
		case SALIR:
			terminado = true;   // el bucle termina y cerrar() envia SALIR
			return null;
		default:
			return "Acción desconocida.";
		}
	}

	/** Pide salir de la sala (sin cerrar la conexion) y espera la confirmacion del servidor. */
	private void salirDeSala() {
		conexion.enviar(new Mensaje(Protocolo.SALIR_SALA));
		synchronized (lock) {
			while (unido && !terminado) {
				try {
					lock.wait();
				} catch (InterruptedException e) {
					terminado = true;
				}
			}
		}
	}

	private String actuar(String comando, String faseReq, List<String> rolReq, String objetivo) {
		if (fase.isEmpty()) {
			return "La partida aún no ha empezado.";
		}
		if (!vivo) {
			return "Estás muerto.";
		}
		if (!fase.equals(faseReq)) {
			return "Eso solo se puede hacer en la fase " + faseReq + ".";
		}
		if (rolReq != null && !rolReq.contains(rol)) {
			return "Tu rol (" + rol + ") no puede hacer eso.";
		}
		if ((comando.equals(Protocolo.VOTAR) || comando.equals(Protocolo.PASAR)) && votado) {
			return "No puedes votar otra vez en este día.";
		}
		if (comando.equals(Protocolo.PASAR)) {
			votado = true;
			conexion.enviar(new Mensaje(Protocolo.PASAR));
			return null;
		}
		if (!Protocolo.nickValido(objetivo)) {
			return "Indica el nick del jugador.";
		}
		String objetivoReal;
		boolean esCompanero;
		synchronized (lock) {
			objetivoReal = buscarIgnoreCase(jugadoresVivos, objetivo);
			esCompanero = buscarIgnoreCase(compañeros, objetivo) != null;
		}
		if (objetivoReal == null) {
			return objetivo + " no está entre los vivos.";
		}
		if (comando.equals(Protocolo.VOTAR) && objetivoReal.equalsIgnoreCase(nick)) {
			return "No puedes votarte a ti mismo.";
		}
		if (comando.equals(Protocolo.VER) && objetivoReal.equalsIgnoreCase(nick)) {
			return "No puedes verte a ti mismo.";
		}
		if (comando.equals(Protocolo.MATAR) && objetivoReal.equalsIgnoreCase(nick)) {
			return "No puedes matarte a ti mismo.";
		}
		if (comando.equals(Protocolo.MATAR) && esCompanero) {
			return objetivoReal + " es tu compañero.";
		}
<<<<<<< Updated upstream
		if (faseReq.equals(Protocolo.FASE_NOCHE) && rol.equals(Protocolo.ROL_BRUJA) && brujaActuoNoche) {
=======
		if (rol.equals(Protocolo.ROL_BRUJA) && brujaActuoNoche
		        && (comando.equals(Protocolo.MATAR) || comando.equals(Protocolo.SALVAR))) {
>>>>>>> Stashed changes
			return "Solo puedes realizar una acción por noche.";
		}
		if (comando.equals(Protocolo.MATAR) && rol.equals(Protocolo.ROL_BRUJA) && brujaMatado) {
			return "No puedes matar otra vez en esta partida.";
		}
		if (comando.equals(Protocolo.SALVAR) && rol.equals(Protocolo.ROL_BRUJA) && brujaSalvado) {
			return "No puedes salvar otra vez en esta partida.";
		}
		if (comando.equals(Protocolo.MATAR) && rol.equals(Protocolo.ROL_LOBO) && loboMatado) {
			return "No puedes matar otra vez en esta noche.";
		}
		if (comando.equals(Protocolo.VER) && rol.equals(Protocolo.ROL_VIDENTE) && videnteVisto) {
			return "No puedes ver otra vez en esta noche.";
		}

		if (comando.equals(Protocolo.MATAR) && rol.equals(Protocolo.ROL_BRUJA)) {
			brujaMatado = true;
			brujaActuoNoche = true;
		}
		if (comando.equals(Protocolo.SALVAR) && rol.equals(Protocolo.ROL_BRUJA)) {
			brujaSalvado = true;
			brujaActuoNoche = true;
		}
		if (comando.equals(Protocolo.MATAR) && rol.equals(Protocolo.ROL_LOBO)) {
			loboMatado = true;
		}
		if (comando.equals(Protocolo.VOTAR)) {
			votado = true;
		}
		if (comando.equals(Protocolo.VER)) {
			videnteVisto = true;
		}
		conexion.enviar(new Mensaje(comando, objetivoReal));
		return null;
	}

	private static String buscarIgnoreCase(List<String> lista, String objetivo) {
		for (String s : lista) {
			if (s.equalsIgnoreCase(objetivo)) {
				return s;
			}
		}
		return null;
	}

	private static boolean esErrorDeSala(String codigo) {
		return Protocolo.ERR_SALA_NO_EXISTE.equals(codigo)
				|| Protocolo.ERR_SALA_LLENA.equals(codigo)
				|| Protocolo.ERR_PARTIDA_EN_CURSO.equals(codigo)
				|| Protocolo.ERR_NO_PERMITIDO.equals(codigo);
	}

	public void gestionar(Mensaje m) {
		switch (m.getComando()) {
		case Protocolo.SALAS:
			List<String> formateadas = formatearSalas(m.getArgs());
			synchronized (lock) {
				salasRecibidas = formateadas;
				lock.notifyAll();
			}
			break;
		case Protocolo.BIENVENIDA:
			nick = m.getArg(0);
			anfitrion = "1".equals(m.getArg(1));
			synchronized (lock) {
				unido = true;
				esperandoUnion = false;
				lock.notifyAll();
			}
			ui.mostrarBienvenida(nick, anfitrion);
			break;
		case Protocolo.SALIR_SALA:
			reset();
			nick = "";
			anfitrion = false;
			idSala = null;
			ui.salidaDeSala();   // antes de despertar al hilo principal
			synchronized (lock) {
				sala.clear();
				idRecibido = null;
				errorSalaEnUnion = false;
				unido = false;
				lock.notifyAll();
			}
			break;
		case Protocolo.SALACREADA:
			synchronized (lock) {
				idRecibido = m.getArg(0);
				esperandoCreacion = false;
				lock.notifyAll();
			}
			break;
		case Protocolo.CONFIG:
			ui.mostrarConfig(m.getArgs());
			break;
		case Protocolo.ANFITRION:
			String nuevoAnfitrion = m.getArg(0);
			anfitrion = nick.equals(nuevoAnfitrion);
			ui.cambioAnfitrion(nuevoAnfitrion, anfitrion);
			break;
		case Protocolo.SALA:
			List<String> copiaSala;
			synchronized (lock) {
				sala = new ArrayList<>(m.getArgs());
				copiaSala = new ArrayList<>(sala);
			}
			ui.mostrarSala(copiaSala);
			break;
		case Protocolo.SALIO:
			synchronized (lock) {
				sala.remove(m.getArg(0));
			}
			ui.jugadorSalio(m.getArg(0));
			break;
		case Protocolo.ENTRO:
			synchronized (lock) {
				sala.add(m.getArg(0));
			}
			ui.jugadorEntro(m.getArg(0));
			break;
		case Protocolo.ROL:
			rol = m.getArg(0);
			List<String> copiaComp;
			synchronized (lock) {
				compañeros = new ArrayList<>(m.getArgsDesde(1));
				copiaComp = new ArrayList<>(compañeros);
			}
			ui.mostrarRol(rol, copiaComp);
			break;
		case Protocolo.FASE:
			fase = m.getArg(0);
			int segundos = 0;
			try {
				if (m.numArgs() > 1 && !m.getArg(1).isEmpty()) {
					segundos = Integer.parseInt(m.getArg(1));
				}
			} catch (NumberFormatException ignored) {
			}
			if (fase.equals(Protocolo.FASE_VOTACION)) {
				votado = false;
			}
			if (fase.equals(Protocolo.FASE_NOCHE)) {
				loboMatado = false;
				videnteVisto = false;
				brujaActuoNoche = false;
			}
			ui.cambioFase(fase, segundos);
			break;
		case Protocolo.VIVOS:
			List<String> copiaVivos;
			synchronized (lock) {
				jugadoresVivos = new ArrayList<>(m.getArgs());
				copiaVivos = new ArrayList<>(jugadoresVivos);
			}
			ui.mostrarVivos(copiaVivos);
			break;
		case Protocolo.VOTO:
			ui.mostrarVoto(m.getArg(0), m.getArg(1));
			break;
		case Protocolo.CHAT:
			ui.mostrarChat(m.getArg(0), m.getArg(1), m.getArg(2));
			break;
		case Protocolo.MUERTO:
			synchronized (lock) {
				jugadoresVivos.remove(m.getArg(0));
			}
			ui.jugadorMuerto(m.getArg(0), m.getArg(1), m.numArgs() >= 3 ? m.getArg(2) : "");
			if (m.getArg(0).equals(nick)) {
				vivo = false;
			}
			break;
		case Protocolo.SIN_MUERTE:
			ui.sinMuerte(m.getArg(0));
			break;
		case Protocolo.VISION:
			ui.mostrarVision(m.getArg(0), m.getArg(1));
			break;
		case Protocolo.INFO:
			ui.mostrarInfo(m.getArg(0));
			break;
		case Protocolo.ERROR:
			String codigo = m.getArg(0);
			ui.mostrarError(codigo, m.getArg(1));
			synchronized (lock) {
				if (esperandoCreacion) {
					esperandoCreacion = false;
					lock.notifyAll();
				}
				if (esperandoUnion) {
					esperandoUnion = false;
					if (esErrorDeSala(codigo)) {
						errorSalaEnUnion = true;
					}
					lock.notifyAll();
				}
			}
			break;
		case Protocolo.FIN:
			ui.finPartida(m.getArg(0), m.getArgsDesde(1));
			reset();
			break;
		default:
			break;
		}
	}

	private static List<String> formatearSalas(List<String> args) {
		List<String> lista = new ArrayList<>();
		for (int i = 0; i + 4 < args.size(); i += 5) {
			String id = args.get(i);
			String nombre = args.get(i + 1);
			String num = args.get(i + 2);
			String max = args.get(i + 3);
			String estado = args.get(i + 4);
			lista.add("[ID " + id + "] " + nombre + " (" + num + "/" + max + ") - " + estado);
		}
		return lista;
	}

	public void desconectar(String motivo) {
		synchronized (lock) {
			if (terminado) {
				return;   // estamos saliendo nosotros: no es un error
			}
			conexionPerdida = true;
			terminado = true;
			lock.notifyAll();
		}
		ui.desconectado(motivo);
	}

	public void reset() {
		fase = "";
		rol = "";
		vivo = true;
		synchronized (lock) {
			compañeros.clear();
			jugadoresVivos.clear();
		}
		brujaMatado = false;
		brujaSalvado = false;
		brujaActuoNoche = false;
		loboMatado = false;
		votado = false;
		videnteVisto = false;
	}
}