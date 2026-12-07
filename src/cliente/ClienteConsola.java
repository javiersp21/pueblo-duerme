package cliente;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

import comun.Protocolo;

public class ClienteConsola implements IClienteUI {
	private static final Map<String, String> MENSAJES_ERROR = Map.ofEntries(
			Map.entry(Protocolo.ERR_NICK_INVALIDO, "Nick no válido (1-16 caracteres: letras sin tilde, números y _)."),
			Map.entry(Protocolo.ERR_NICK_EN_USO, "Ese nick ya está en uso en la sala."),
			Map.entry(Protocolo.ERR_SALA_LLENA, "La sala está llena."),
			Map.entry(Protocolo.ERR_PARTIDA_EN_CURSO, "La partida ya está en curso en esa sala."),
			Map.entry(Protocolo.ERR_NO_ANFITRION, "Solo el anfitrión puede hacer eso."),
			Map.entry(Protocolo.ERR_FALTAN_JUGADORES, "Faltan jugadores para poder empezar la partida."),
			Map.entry(Protocolo.ERR_FUERA_DE_FASE, "No puedes hacer esa acción en esta fase."),
			Map.entry(Protocolo.ERR_NO_PERMITIDO, "Acción no permitida."),
			Map.entry(Protocolo.ERR_JUGADOR_NO_VALIDO, "El jugador indicado no es válido para esa acción."),
			Map.entry(Protocolo.ERR_COMANDO_DESCONOCIDO, "Comando desconocido para el servidor."),
			Map.entry(Protocolo.ERR_NO_UNIDO, "Aún no te has unido a ninguna sala."),
			Map.entry(Protocolo.ERR_SALA_NO_EXISTE, "La sala indicada no existe."),
			Map.entry(Protocolo.ERR_CONFIG_INVALIDA, "Configuración de sala no válida.")
	);

	private final Scanner scanner = new Scanner(System.in);

	// ---------- Entrada ----------

	@Override
	public String pedirServidor() {
		System.out.print("IP o nombre del servidor (/salir para salir): ");
		String s = leer();
		return (s == null || s.equalsIgnoreCase("/salir")) ? null : s;
	}

	@Override
	public String pedirNick(boolean puedeVolver) {
		System.out.print("Nick (" + (puedeVolver ? "/volver para cambiar de sala, " : "") + "/salir para salir): ");
		String s = leer();
		if (s == null || s.equalsIgnoreCase("/salir")) {
			return null;
		}
		if (puedeVolver && s.equalsIgnoreCase("/volver")) {
			return IClienteUI.VOLVER;
		}
		return s;
	}

	private String leer() {
		return scanner.hasNextLine() ? scanner.nextLine().trim() : null;
	}

	@Override
	public Accion leerAccion() {
		String linea;
		while ((linea = leer()) != null) {
			if (linea.isEmpty()) {
				continue;
			}
			if (!linea.startsWith("/")) {
				return new Accion(Accion.Tipo.CHAT, linea);
			}
			String[] partes = linea.split("\\s+", 2);
			String arg = partes.length > 1 ? partes[1].trim() : "";
			switch (partes[0].toLowerCase()) {
			case "/empezar": return new Accion(Accion.Tipo.EMPEZAR);
			case "/editar":  return new Accion(Accion.Tipo.EDITAR);
			case "/votar":   return new Accion(Accion.Tipo.VOTAR, arg);
			case "/pasar":   return new Accion(Accion.Tipo.PASAR);
			case "/matar":   return new Accion(Accion.Tipo.MATAR, arg);
			case "/salvar":  return new Accion(Accion.Tipo.SALVAR, arg);
			case "/ver":     return new Accion(Accion.Tipo.VER, arg);
			case "/salir":   return new Accion(Accion.Tipo.SALIR);
			case "/ayuda":   mostrarAyuda(); break;      // solo afecta a la interfaz
			default:         System.out.println("Comando desconocido. Escribe /ayuda.");
			}
		}
		return null;
	}

	private void mostrarAyuda() {
		System.out.println("Comandos: /empezar  /editar  /votar <nick>  /pasar  /matar <nick>  /salvar <nick>  /ver <nick>  /ayuda  /salir");
		System.out.println("Cualquier otro texto se envía como chat.");
	}

	// ---------- Salida ----------

	@Override
	public void mostrarAviso(String texto) {
		System.out.println(texto);
	}

	@Override
	public void mostrarBienvenida(String nick, boolean anfitrion) {
		System.out.println("== Conectado como " + nick + " ==");
		if (anfitrion) {
			System.out.println("Eres el anfitrión: escribe /empezar cuando haya jugadores (o /editar para cambiar la sala).");
		}
		mostrarAyuda();
	}

	@Override
	public void mostrarConfig(List<String> config) {
		if (config.size() < 10) {
			return;
		}
		String revelar = "1".equals(config.get(5)) ? "Sí" : "No";
		String votoPub = "1".equals(config.get(6)) ? "Sí" : "No";
		System.out.println("[Config] Sala \"" + config.get(0) + "\" | Max: " + config.get(1)
				+ " | Lobos: " + config.get(2) + ", Brujas: " + config.get(3) + ", Videntes: " + config.get(4)
				+ " | Revelar rol: " + revelar + " | Voto público: " + votoPub
				+ " | Tiempos(s): noche=" + config.get(7) + ", debate=" + config.get(8) + ", votación=" + config.get(9));
	}

	@Override
	public void cambioAnfitrion(String nuevoAnfitrion, boolean eresTu) {
		System.out.println("*** Nuevo anfitrión de la sala: " + nuevoAnfitrion
				+ (eresTu ? " (tú). Puedes usar /empezar o /editar." : ".") + " ***");
	}

	@Override
	public void mostrarSala(List<String> jugadores) {
		System.out.println("En la sala: " + jugadores);
	}

	@Override
	public void jugadorEntro(String nick) {
		System.out.println("-> " + nick + " ha entrado.");
	}

	@Override
	public void jugadorSalio(String nick) {
		System.out.println("<- " + nick + " se ha ido.");
	}

	@Override
	public void mostrarRol(String rol, List<String> companeros) {
		System.out.println("=== Tu rol es: " + rol + " ===");
		if (Protocolo.ROL_LOBO.equals(rol) && !companeros.isEmpty()) {
			System.out.println("Compañeros: " + companeros);
		}
	}

	@Override
	public void cambioFase(String fase, int segundos) {
		System.out.println("##### " + fase + (segundos > 0 ? " (" + segundos + "s)" : "") + " #####");
	}

	@Override
	public void mostrarVivos(List<String> vivos) {
		System.out.println("Siguen vivos: " + vivos);
	}

	@Override
	public void mostrarVoto(String votante, String elegido) {
		if (elegido == null || elegido.isEmpty()) {
			System.out.println("[Voto] " + votante + " ha pasado.");
		} else {
			System.out.println("[Voto] " + votante + " -> " + elegido);
		}
	}

	@Override
	public void mostrarChat(String canal, String autor, String texto) {
		String prefijo = "";
		if (Protocolo.CANAL_LOBOS.equals(canal)) {
			prefijo = "[LOBOS] ";
		} else if (Protocolo.CANAL_MUERTOS.equals(canal)) {
			prefijo = "[MUERTOS] ";
		}
		System.out.println(prefijo + autor + ": " + texto);
	}

	@Override
	public void jugadorMuerto(String nick, String causa, String rol) {
		if (!rol.isEmpty()) {
			System.out.println("*** " + nick + " ha muerto (" + causa + "). Era " + rol + ". ***");
		} else {
			System.out.println("*** " + nick + " ha muerto (" + causa + "). ***");
		}
	}

	@Override
	public void sinMuerte(String causa) {
		if (Protocolo.CAUSA_NOCHE.equals(causa)) {
			System.out.println("*** Nadie ha muerto esta noche. ***");
		} else if (Protocolo.CAUSA_VOTO.equals(causa)) {
			System.out.println("*** No hubo linchamiento. ***");
		}
	}

	@Override
	public void mostrarVision(String nick, String rol) {
		System.out.println("[Visión] " + nick + " es " + rol + ".");
	}

	@Override
	public void mostrarInfo(String texto) {
		System.out.println("[Info] " + texto);
	}

	@Override
	public void mostrarError(String codigo, String texto) {
		String desc = MENSAJES_ERROR.getOrDefault(codigo, codigo);
		if (texto != null && !texto.isEmpty()) {
			System.out.println("[Error " + codigo + "] " + desc + " (" + texto + ")");
		} else {
			System.out.println("[Error] " + desc);
		}
	}

	@Override
	public void finPartida(String ganador, List<String> roles) {
		System.out.println("=== FIN: ganan " + ganador + " === " + roles);
	}

	@Override
	public void desconectado(String motivo) {
		System.out.println("*** " + motivo);
		System.exit(0);      // el hilo principal puede estar bloqueado en el teclado
	}

	@Override
	public Boolean crearSala() {
		while (true) {
			System.out.print("¿Quieres crear una sala nueva? (S/N, /salir para salir): ");
			String entrada = leer();
			if (entrada == null || entrada.equalsIgnoreCase("/salir")) {
				return null;
			}
			String lower = entrada.toLowerCase();
			if (lower.equals("s") || lower.equals("y")) {
				return Boolean.TRUE;
			}
			if (lower.equals("n")) {
				return Boolean.FALSE;
			}
		}
	}

	@Override
	public void mostrarSalas(List<String> salas) {
		System.out.println("SALAS DISPONIBLES:");
		if (salas.isEmpty()) {
			System.out.println("  (No hay salas disponibles. Pulsa Enter para actualizar o escribe /volver.)");
		} else {
			for (String sala : salas) {
				System.out.println("  " + sala);
			}
		}
		System.out.println();
	}

	@Override
	public String pedirIdSala() {
		System.out.print("Introduce el ID de la sala (Enter = actualizar, /volver = atrás, /salir = salir): ");
		String s = leer();
		if (s == null || s.equalsIgnoreCase("/salir")) {
			return null;
		}
		if (s.equalsIgnoreCase("/volver") || s.equalsIgnoreCase("volver")) {
			return IClienteUI.VOLVER;
		}
		return s;
	}

	@Override
	public String pedirNombreSala() {
		while (true) {
			System.out.print("¿Nombre de la sala? (/volver para atrás, /salir para salir): ");
			String nombre = leer();
			if (nombre == null || nombre.equalsIgnoreCase("/salir")) {
				return null;
			}
			if (nombre.equalsIgnoreCase("/volver")) {
				return IClienteUI.VOLVER;
			}
			String limpio = Protocolo.limpiarTexto(nombre);
			if (!limpio.isEmpty()) {
				return limpio;
			}
		}
	}

	private int pedirNumeroEnRango(String pregunta, int min, int max) {
		while (true) {
			System.out.print(pregunta + " (" + min + "-" + max + ", /volver para atrás): ");
			String linea = leer();
			if (linea == null || linea.equalsIgnoreCase("/salir")) {
				return Integer.MIN_VALUE;
			}
			if (linea.equalsIgnoreCase("/volver")) {
				return IClienteUI.VOLVER_NUM;
			}
			try {
				int n = Integer.parseInt(linea);
				if (n >= min && n <= max) {
					return n;
				}
			} catch (NumberFormatException ignored) {
			}
		}
	}

	private String pedirBooleanoOpcional(String pregunta, boolean defecto) {
		while (true) {
			System.out.print(pregunta + " (S/N, Enter = " + (defecto ? "S" : "N") + ", /volver para atrás): ");
			String linea = leer();
			if (linea == null || linea.equalsIgnoreCase("/salir")) {
				return null;
			}
			if (linea.equalsIgnoreCase("/volver")) {
				return IClienteUI.VOLVER;
			}
			if (linea.isEmpty()) {
				return "";
			}
			String lower = linea.toLowerCase();
			if (lower.equals("s") || lower.equals("y") || lower.equals("1")) {
				return "1";
			}
			if (lower.equals("n") || lower.equals("0")) {
				return "0";
			}
		}
	}

	private String pedirSegundosOpcional(String pregunta, int defecto) {
		while (true) {
			System.out.print(pregunta + " (5-300, Enter = " + defecto + ", /volver para atrás): ");
			String linea = leer();
			if (linea == null || linea.equalsIgnoreCase("/salir")) {
				return null;
			}
			if (linea.equalsIgnoreCase("/volver")) {
				return IClienteUI.VOLVER;
			}
			if (linea.isEmpty()) {
				return "";
			}
			try {
				int n = Integer.parseInt(linea);
				if (n >= 5 && n <= 300) {
					return String.valueOf(n);
				}
			} catch (NumberFormatException ignored) {
			}
		}
	}

	@Override
	public int pedirNumeroMaximo(int min, int max) {
		return pedirNumeroEnRango("¿Número máximo de jugadores?", min, max);
	}

	@Override
	public int pedirNumeroLobos(int max) {
		return pedirNumeroEnRango("¿Número de lobos?", 1, max);
	}

	@Override
	public int pedirNumeroBrujas(int max) {
		return pedirNumeroEnRango("¿Número de brujas?", 0, max);
	}

	@Override
	public int pedirNumeroVidentes(int max) {
		return pedirNumeroEnRango("¿Número de videntes?", 0, max);
	}

	@Override
	public List<String> pedirOpcionesAvanzadas() {
		while (true) {
			System.out.print("¿Configurar opciones avanzadas (revelar rol, voto público, tiempos)? (S/N, Enter = defecto, /volver = atrás): ");
			String resp = leer();
			if (resp == null || resp.equalsIgnoreCase("/salir")) {
				return null;
			}
			if (resp.equalsIgnoreCase("/volver")) {
				return List.of(IClienteUI.VOLVER);
			}
			if (resp.isEmpty() || resp.equalsIgnoreCase("n")) {
				return new ArrayList<>();
			}
			if (resp.equalsIgnoreCase("s") || resp.equalsIgnoreCase("y")) {
				break;
			}
		}
		List<String> opciones = new ArrayList<>();
		String revelar = pedirBooleanoOpcional("¿Revelar el rol al morir?", true);
		if (IClienteUI.VOLVER.equals(revelar)) return List.of(IClienteUI.VOLVER);
		String votoPub = pedirBooleanoOpcional("¿Votación pública?", false);
		if (IClienteUI.VOLVER.equals(votoPub)) return List.of(IClienteUI.VOLVER);
		String segNoche = pedirSegundosOpcional("Duración de la noche en segundos", 30);
		if (IClienteUI.VOLVER.equals(segNoche)) return List.of(IClienteUI.VOLVER);
		String segDebate = pedirSegundosOpcional("Duración del debate en segundos", 60);
		if (IClienteUI.VOLVER.equals(segDebate)) return List.of(IClienteUI.VOLVER);
		String segVotacion = pedirSegundosOpcional("Duración de la votación en segundos", 20);
		if (IClienteUI.VOLVER.equals(segVotacion)) return List.of(IClienteUI.VOLVER);
		if (revelar == null || votoPub == null || segNoche == null || segDebate == null || segVotacion == null) {
			return null;
		}
		opciones.add(revelar);
		opciones.add(votoPub);
		opciones.add(segNoche);
		opciones.add(segDebate);
		opciones.add(segVotacion);
		return opciones;
	}
}
